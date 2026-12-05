package mx.com.liverpool.customerorders.order.adapter.out.mongo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import mx.com.liverpool.customerorders.order.application.port.out.OrderChanges;
import mx.com.liverpool.customerorders.order.application.port.out.OrderRepository;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.BulkOperations.BulkMode;
import org.springframework.data.mongodb.core.FindAndReplaceOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/**
 * Guarda la copia local de los pedidos en la colección {@code orders} de MongoDB.
 *
 * <p>Cada sincronización reemplaza la copia en una sola escritura masiva: inserta los pedidos
 * nuevos, reemplaza los que cambiaron y borra los que ya no existen; los que no cambiaron no se
 * escriben. Las inserciones son upserts, así que repetir una escritura a medias no choca.
 *
 * <p>Los pedidos se ordenan por número de pedido como texto, el mismo orden de {@code orders} en
 * cada cliente.
 */
public class MongoOrderRepository implements OrderRepository {

  /** Nombre del índice por cliente y número de pedido. */
  public static final String CUSTOMER_INDEX = "userId_orderRef";

  private static final String ID = "_id";
  private static final String USER_ID = OrderDocument.USER_ID;

  private final MongoTemplate mongoTemplate;

  /**
   * Crea el repositorio.
   *
   * @param mongoTemplate el acceso a MongoDB
   */
  public MongoOrderRepository(MongoTemplate mongoTemplate) {
    this.mongoTemplate = Objects.requireNonNull(mongoTemplate, "mongoTemplate");
  }

  /**
   * Crea los índices de la colección si no existen. Se puede llamar más de una vez.
   *
   * <p>El índice por cliente incluye el número de pedido: da el orden de los pedidos de cada
   * cliente y responde solo, sin leer los documentos, las consultas que piden sus números.
   */
  public void createIndexes() {
    mongoTemplate
        .indexOps(OrderDocument.class)
        .createIndex(
            new Index()
                .on(USER_ID, Sort.Direction.ASC)
                .on(ID, Sort.Direction.ASC)
                .named(CUSTOMER_INDEX));
  }

  @Override
  public OrderChanges replaceAll(List<Order> orders) {
    Map<String, OrderDocument> saved =
        mongoTemplate.findAll(OrderDocument.class).stream()
            .collect(Collectors.toMap(OrderDocument::orderRef, Function.identity()));
    BulkOperations bulk = mongoTemplate.bulkOps(BulkMode.UNORDERED, OrderDocument.class);
    Set<String> received = new HashSet<>();
    int inserted = 0;
    int updated = 0;
    for (Order order : orders) {
      OrderDocument document = OrderDocument.from(order);
      received.add(document.orderRef());
      OrderDocument previous = saved.get(document.orderRef());
      if (document.equals(previous)) {
        continue;
      }
      bulk.replaceOne(
          byId(document.orderRef()), document, FindAndReplaceOptions.options().upsert());
      if (previous == null) {
        inserted++;
      } else {
        updated++;
      }
    }
    List<String> gone = saved.keySet().stream().filter(ref -> !received.contains(ref)).toList();
    if (!gone.isEmpty()) {
      bulk.remove(Query.query(Criteria.where(ID).in(gone)));
    }
    if (inserted + updated + gone.size() > 0) {
      bulk.execute();
    }
    return new OrderChanges(inserted, updated, gone.size());
  }

  @Override
  public Optional<Order> findByNumber(OrderNumber orderNumber) {
    return Optional.ofNullable(mongoTemplate.findById(orderNumber.value(), OrderDocument.class))
        .map(OrderDocument::toOrder);
  }

  @Override
  public Page<Order> findByCustomer(CustomerId customerId, PageRequest pageRequest) {
    Query query =
        byCustomer(customerId)
            .with(Sort.by(Sort.Direction.ASC, ID))
            .skip(pageRequest.offset())
            .limit(pageRequest.size());
    List<Order> content =
        mongoTemplate.find(query, OrderDocument.class).stream()
            .map(OrderDocument::toOrder)
            .toList();
    long total = mongoTemplate.count(byCustomer(customerId), OrderDocument.class);
    return new Page<>(content, pageRequest, total);
  }

  @Override
  public List<OrderNumber> findNumbersByCustomer(CustomerId customerId) {
    Query query = byCustomer(customerId).with(Sort.by(Sort.Direction.ASC, ID));
    query.fields().include(ID);
    return mongoTemplate.find(query, Document.class, OrderDocument.COLLECTION).stream()
        .map(number -> new OrderNumber(number.getString(ID)))
        .toList();
  }

  @Override
  public Map<CustomerId, List<OrderNumber>> findNumbersGroupedByCustomer() {
    Query query = new Query().with(Sort.by(Sort.Direction.ASC, USER_ID, ID));
    query.fields().include(ID).include(USER_ID);
    Map<CustomerId, List<OrderNumber>> numbers = new LinkedHashMap<>();
    for (Document order : mongoTemplate.find(query, Document.class, OrderDocument.COLLECTION)) {
      numbers
          .computeIfAbsent(new CustomerId(order.getString(USER_ID)), customer -> new ArrayList<>())
          .add(new OrderNumber(order.getString(ID)));
    }
    numbers.replaceAll((customer, orders) -> List.copyOf(orders));
    return numbers;
  }

  @Override
  public List<Order> findAll() {
    return mongoTemplate
        .find(new Query().with(Sort.by(Sort.Direction.ASC, ID)), OrderDocument.class)
        .stream()
        .map(OrderDocument::toOrder)
        .toList();
  }

  private static Query byCustomer(CustomerId customerId) {
    return Query.query(Criteria.where(USER_ID).is(customerId.value()));
  }

  private static Query byId(String orderRef) {
    return Query.query(Criteria.where(ID).is(orderRef));
  }
}
