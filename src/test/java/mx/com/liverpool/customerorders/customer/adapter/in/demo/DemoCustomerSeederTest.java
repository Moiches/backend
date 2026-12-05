package mx.com.liverpool.customerorders.customer.adapter.in.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.UUID;
import mx.com.liverpool.customerorders.customer.application.CustomerService;
import mx.com.liverpool.customerorders.customer.application.InMemoryCustomerRepository;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerData;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException;
import mx.com.liverpool.customerorders.customer.domain.Email;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;
import mx.com.liverpool.customerorders.order.OrderFixtures;
import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import mx.com.liverpool.customerorders.order.application.OrderQueryService;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;
import org.junit.jupiter.api.Test;

/**
 * La siembra de los clientes de la demo, con el servicio real de Clientes sobre repositorios en
 * memoria.
 */
class DemoCustomerSeederTest {

  private static final CustomerId JORGE = new CustomerId("12665a1b2c3d4e5f6a7b8c9d0e");
  private static final PageRequest ALL = new PageRequest(0, 20);

  private final InMemoryCustomerRepository repository = new InMemoryCustomerRepository();
  private final InMemoryOrderRepository orderCopy = new InMemoryOrderRepository();
  private final CustomerService service =
      new CustomerService(repository, new OrderQueryService(orderCopy), UUID::randomUUID);
  private final DemoCustomerSeeder seeder =
      new DemoCustomerSeeder(service, service, DemoCustomers.all());

  @Test
  void registersTheDemoCustomersWithTheirOrdersAndAddresses() {
    orderCopy.replaceAll(List.of(OrderFixtures.ofNonUuidCustomer()));

    int registered = seeder.seed();

    assertThat(registered).isEqualTo(6);
    assertThat(service.list(ALL).content())
        .extracting(Customer::id)
        .containsExactlyElementsOf(
            DemoCustomers.all().stream().map(DemoCustomer::customerId).toList());
    Customer jorge = service.get(JORGE);
    assertThat(jorge.orders()).containsExactly(OrderFixtures.NON_UUID_CUSTOMER_ORDER);
    assertThat(jorge.shippingAddresses())
        .extracting(ShippingAddress::street, ShippingAddress::isDefault)
        .containsExactly(
            tuple("Avenida Constitución", true), tuple("Calle Padre Mier", false));
  }

  @Test
  void doesNotDuplicateAnythingWhenItRunsAgain() {
    seeder.seed();

    int registered = seeder.seed();

    assertThat(registered).isZero();
    assertThat(service.list(ALL).totalElements()).isEqualTo(6);
    assertThat(service.listShippingAddresses(JORGE)).hasSize(2);
  }

  @Test
  void leavesAnExistingCustomerAsItIs() {
    service.register(
        JORGE,
        new CustomerData("Jorge Luis", "Ramírez", "Soto", new Email("jl.ramirez@example.com")));

    int registered = seeder.seed();

    assertThat(registered).isEqualTo(5);
    assertThat(service.get(JORGE).firstName()).isEqualTo("Jorge Luis");
    assertThat(service.listShippingAddresses(JORGE)).isEmpty();
  }

  @Test
  void skipsTheCustomerWhoseEmailIsTaken() {
    service.register(
        new CustomerId("otro-cliente"),
        new CustomerData("Jorge", "Ramírez", null, new Email("Jorge.Ramirez@example.com")));

    int registered = seeder.seed();

    assertThat(registered).isEqualTo(5);
    assertThatThrownBy(() -> service.get(JORGE)).isInstanceOf(CustomerNotFoundException.class);
  }

  @Test
  void failuresStayInTheLog() {
    InMemoryCustomerRepository unavailable =
        new InMemoryCustomerRepository() {
          @Override
          public synchronized Customer add(Customer customer) {
            throw new IllegalStateException("MongoDB no responde");
          }
        };
    CustomerService failing =
        new CustomerService(
            unavailable, new OrderQueryService(new InMemoryOrderRepository()), UUID::randomUUID);
    DemoCustomerSeeder failingSeeder =
        new DemoCustomerSeeder(failing, failing, DemoCustomers.all());

    assertThatNoException().isThrownBy(failingSeeder::seedOnStartup);
  }
}
