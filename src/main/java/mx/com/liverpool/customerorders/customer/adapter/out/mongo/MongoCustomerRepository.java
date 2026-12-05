package mx.com.liverpool.customerorders.customer.adapter.out.mongo;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import mx.com.liverpool.customerorders.customer.application.port.out.CustomerRepository;
import mx.com.liverpool.customerorders.customer.application.port.out.VersionConflictException;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.CustomerAlreadyExistsException;
import mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.BulkOperations.BulkMode;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/**
 * Guarda a los clientes en la colección {@code customers} de MongoDB.
 *
 * <p>Las reglas de unicidad las cumple la base, aunque lleguen solicitudes simultáneas: el
 * identificador es el {@code _id}, y el correo tiene un índice único sobre su versión en
 * minúsculas. Los cambios se guardan con concurrencia optimista sobre el campo
 * {@code version}.
 *
 * <p>El recálculo de {@code orders} tras cada sincronización se hace en una sola escritura
 * masiva, sin leer a los clientes: cada actualización solo aplica si los pedidos guardados son
 * distintos, y entonces sube la versión.
 */
public class MongoCustomerRepository implements CustomerRepository {

  /** Nombre del índice único sobre el correo en minúsculas. */
  public static final String EMAIL_INDEX = "email_key";

  private static final String ID = "_id";
  private static final String ORDERS = CustomerDocument.ORDERS;

  private final MongoTemplate mongoTemplate;

  /**
   * Crea el repositorio.
   *
   * @param mongoTemplate el acceso a MongoDB
   */
  public MongoCustomerRepository(MongoTemplate mongoTemplate) {
    this.mongoTemplate = Objects.requireNonNull(mongoTemplate, "mongoTemplate");
  }

  /**
   * Crea los índices de la colección si no existen. Se puede llamar más de una vez.
   *
   * <p>Corre al arrancar la aplicación, antes de atender solicitudes, para que ningún correo
   * repetido se cuele antes de que exista el índice único.
   */
  public void createIndexes() {
    mongoTemplate
        .indexOps(CustomerDocument.class)
        .createIndex(
            new Index()
                .on(CustomerDocument.EMAIL_KEY, Sort.Direction.ASC)
                .unique()
                .named(EMAIL_INDEX));
  }

  @Override
  public Optional<Customer> findById(CustomerId customerId) {
    CustomerDocument document = mongoTemplate.findById(customerId.value(), CustomerDocument.class);
    return Optional.ofNullable(document).map(CustomerDocument::toCustomer);
  }

  @Override
  public boolean exists(CustomerId customerId) {
    return mongoTemplate.exists(byId(customerId), CustomerDocument.class);
  }

  @Override
  public Customer add(Customer customer) {
    try {
      return mongoTemplate.insert(CustomerDocument.from(customer)).toCustomer();
    } catch (DuplicateKeyException duplicate) {
      // El error de MongoDB no dice de forma estable qué índice chocó. Si el _id ya existe, se
      // reporta ese choque; si no, el que chocó fue el correo.
      if (mongoTemplate.exists(byId(customer.id()), CustomerDocument.class)) {
        throw new CustomerAlreadyExistsException(customer.id());
      }
      throw new EmailAlreadyRegisteredException();
    }
  }

  @Override
  public Customer update(Customer customer) {
    try {
      return mongoTemplate.save(CustomerDocument.from(customer)).toCustomer();
    } catch (OptimisticLockingFailureException conflict) {
      throw new VersionConflictException(customer.id(), customer.version());
    } catch (DuplicateKeyException duplicate) {
      // El _id no cambia al guardar, así que el único índice que puede chocar es el del correo.
      throw new EmailAlreadyRegisteredException();
    }
  }

  @Override
  public boolean delete(CustomerId customerId) {
    return mongoTemplate.remove(byId(customerId), CustomerDocument.class).getDeletedCount() > 0;
  }

  @Override
  public Page<Customer> findAll(PageRequest pageRequest) {
    Query query =
        new Query()
            .with(Sort.by(Sort.Direction.ASC, ID))
            .skip(pageRequest.offset())
            .limit(pageRequest.size());
    List<Customer> content =
        mongoTemplate.find(query, CustomerDocument.class).stream()
            .map(CustomerDocument::toCustomer)
            .toList();
    long total = mongoTemplate.count(new Query(), CustomerDocument.class);
    return new Page<>(content, pageRequest, total);
  }

  @Override
  public int replaceOrders(Map<CustomerId, List<OrderNumber>> ordersByCustomer) {
    BulkOperations bulk = mongoTemplate.bulkOps(BulkMode.UNORDERED, CustomerDocument.class);
    ordersByCustomer.forEach(
        (customerId, orders) -> {
          List<String> values = orders.stream().map(OrderNumber::value).toList();
          bulk.updateOne(
              Query.query(Criteria.where(ID).is(customerId.value()).and(ORDERS).ne(values)),
              replacingOrders(values));
        });
    List<String> withOrders = ordersByCustomer.keySet().stream().map(CustomerId::value).toList();
    bulk.updateMulti(
        Query.query(Criteria.where(ID).nin(withOrders).and(ORDERS).ne(List.of())),
        replacingOrders(List.of()));
    return bulk.execute().getModifiedCount();
  }

  private static Update replacingOrders(List<String> orders) {
    return new Update().set(ORDERS, orders).inc(CustomerDocument.VERSION, 1);
  }

  private static Query byId(CustomerId customerId) {
    return Query.query(Criteria.where(ID).is(customerId.value()));
  }
}
