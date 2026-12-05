package mx.com.liverpool.customerorders.customer.adapter.out.mongo;

import static mx.com.liverpool.customerorders.customer.CustomerFixtures.JORGE;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.MARIA;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.address;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.jorge;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.juarez;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.maria;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.mariaData;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import mx.com.liverpool.customerorders.RunningApplication;
import mx.com.liverpool.customerorders.customer.application.port.out.VersionConflictException;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.CustomerAlreadyExistsException;
import mx.com.liverpool.customerorders.customer.domain.Email;
import mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexField;
import org.springframework.data.mongodb.core.query.Query;

/**
 * El repositorio de clientes contra MongoDB real: unicidad del identificador y del correo,
 * concurrencia optimista, paginación y el recálculo de los pedidos de cada cliente.
 *
 * <p>Usa el contexto de las demás pruebas de integración, así que el índice del correo es el que
 * crea la aplicación al arrancar.
 */
@RunningApplication
class MongoCustomerRepositoryIT {

  @Autowired
  private MongoCustomerRepository repository;

  @Autowired
  private MongoTemplate mongoTemplate;

  @BeforeEach
  void startWithoutCustomers() {
    mongoTemplate.remove(new Query(), CustomerDocument.class);
  }

  @Test
  void theApplicationCreatesTheUniqueEmailIndexAtStartup() {
    assertThat(mongoTemplate.indexOps(CustomerDocument.class).getIndexInfo())
        .filteredOn(index -> index.getName().equals(MongoCustomerRepository.EMAIL_INDEX))
        .singleElement()
        .satisfies(
            index -> {
              assertThat(index.isUnique()).isTrue();
              assertThat(index.getIndexFields())
                  .extracting(IndexField::getKey)
                  .containsExactly(CustomerDocument.EMAIL_KEY);
            });
  }

  @Test
  void keepsEveryFieldOfTheCustomer() {
    Customer customer =
        Customer.restore(
            MARIA,
            "María",
            "Hernández",
            "López",
            mariaData().email(),
            List.of(address(true), juarez(false).toShippingAddress(UUID.randomUUID())),
            List.of(new OrderNumber("3010091676"), new OrderNumber("632005897")),
            Customer.INITIAL_VERSION);

    repository.add(customer);

    Customer found = repository.findById(MARIA).orElseThrow();
    assertThat(found).usingRecursiveComparison().isEqualTo(customer);
  }

  @Test
  void rejectsRepeatedIdentifier() {
    repository.add(maria());
    Customer sameId =
        Customer.register(MARIA, "Otra", "Persona", null, new Email("otra@example.com"));

    assertThatThrownBy(() -> repository.add(sameId))
        .isInstanceOf(CustomerAlreadyExistsException.class);
  }

  @Test
  void rejectsTheEmailOfAnotherCustomerIgnoringCase() {
    repository.add(maria());
    Customer sameEmail =
        Customer.register(
            JORGE, "Jorge", "Ramírez", null, new Email("MARIA.Hernandez@example.com"));

    assertThatThrownBy(() -> repository.add(sameEmail))
        .isInstanceOf(EmailAlreadyRegisteredException.class);
  }

  @Test
  void savesChangesAndMovesToTheNextVersion() {
    repository.add(maria());
    Customer read = repository.findById(MARIA).orElseThrow();
    read.addShippingAddress(address(false));

    Customer saved = repository.update(read);

    assertThat(saved.version()).isEqualTo(1);
    assertThat(repository.findById(MARIA).orElseThrow().shippingAddresses()).hasSize(1);
  }

  @Test
  void rejectsChangesReadBeforeAnotherSavedChange() {
    repository.add(maria());
    Customer first = repository.findById(MARIA).orElseThrow();
    Customer second = repository.findById(MARIA).orElseThrow();
    repository.update(first);

    assertThatThrownBy(() -> repository.update(second))
        .isInstanceOf(VersionConflictException.class);
  }

  @Test
  void changesToDeletedCustomerConflictInsteadOfRecreatingIt() {
    repository.add(maria());
    Customer read = repository.findById(MARIA).orElseThrow();
    repository.delete(MARIA);

    assertThatThrownBy(() -> repository.update(read)).isInstanceOf(VersionConflictException.class);
    assertThat(repository.findById(MARIA)).isEmpty();
  }

  @Test
  void rejectsChangingToTheEmailOfAnotherCustomer() {
    repository.add(maria());
    repository.add(jorge());
    Customer read = repository.findById(JORGE).orElseThrow();
    read.changeData("Jorge", "Ramírez", null, new Email("Maria.Hernandez@example.com"));

    assertThatThrownBy(() -> repository.update(read))
        .isInstanceOf(EmailAlreadyRegisteredException.class);
  }

  @Test
  void deletesForever() {
    repository.add(maria());

    assertThat(repository.delete(MARIA)).isTrue();
    assertThat(repository.findById(MARIA)).isEmpty();
    assertThat(repository.delete(MARIA)).isFalse();
  }

  @Test
  void replacesOnlyTheOrdersThatChangedAndMovesThoseCustomersToTheNextVersion() {
    repository.add(maria());
    repository.add(jorge());
    List<OrderNumber> mariaOrders =
        List.of(new OrderNumber("3010091676"), new OrderNumber("632005897"));

    assertThat(repository.replaceOrders(Map.of(MARIA, mariaOrders))).isOne();
    assertThat(repository.replaceOrders(Map.of(MARIA, mariaOrders))).isZero();

    Customer maria = repository.findById(MARIA).orElseThrow();
    assertThat(maria.orders()).isEqualTo(mariaOrders);
    assertThat(maria.version()).isEqualTo(1);
    assertThat(repository.findById(JORGE).orElseThrow().version()).isZero();
  }

  @Test
  void customersWithoutOrdersInTheCopyAreLeftWithoutOrders() {
    repository.add(
        Customer.restore(
            MARIA,
            "María",
            "Hernández",
            "López",
            mariaData().email(),
            List.of(),
            List.of(new OrderNumber("3010091676")),
            Customer.INITIAL_VERSION));

    assertThat(repository.replaceOrders(Map.of())).isOne();
    assertThat(repository.findById(MARIA).orElseThrow().orders()).isEmpty();
  }

  @Test
  void listsCustomersByIdentifierInPages() {
    repository.add(maria());
    repository.add(jorge());

    Page<Customer> first = repository.findAll(new PageRequest(0, 1));
    Page<Customer> second = repository.findAll(new PageRequest(1, 1));

    assertThat(first.content()).extracting(Customer::id).containsExactly(JORGE);
    assertThat(second.content()).extracting(Customer::id).containsExactly(MARIA);
    assertThat(first.totalElements()).isEqualTo(2);
  }
}
