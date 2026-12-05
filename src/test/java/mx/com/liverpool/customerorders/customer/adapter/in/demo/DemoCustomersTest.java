package mx.com.liverpool.customerorders.customer.adapter.in.demo;

import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import mx.com.liverpool.customerorders.customer.domain.Email;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import org.junit.jupiter.api.Test;

/** Los clientes de la demo frente a los pedidos de la copia JSON del sistema de pedidos. */
class DemoCustomersTest {

  private static final CustomerId MARIA = new CustomerId("75c97531-abf5-4524-8107-90aa48d08efc");

  @Test
  void includesEveryCustomerWithOrdersButMariaAndOneWithout() throws IOException {
    Set<CustomerId> withOrders = customersWithOrders();
    Set<CustomerId> demo =
        DemoCustomers.all().stream().map(DemoCustomer::customerId).collect(toSet());

    Set<CustomerId> missing = new HashSet<>(withOrders);
    missing.removeAll(demo);
    Set<CustomerId> withoutOrders = new HashSet<>(demo);
    withoutOrders.removeAll(withOrders);

    assertThat(missing).containsExactly(MARIA);
    assertThat(withoutOrders).hasSize(1);
  }

  @Test
  void usesDistinctExampleEmails() {
    List<Email> emails = DemoCustomers.all().stream().map(c -> c.data().email()).toList();

    assertThat(emails).extracting(Email::value).allMatch(email -> email.endsWith("@example.com"));
    assertThat(emails).extracting(Email::key).doesNotHaveDuplicates();
  }

  private static Set<CustomerId> customersWithOrders() throws IOException {
    try (InputStream json =
        DemoCustomersTest.class.getResourceAsStream("/order-system/pedidos.json")) {
      Set<CustomerId> customers = new HashSet<>();
      for (JsonNode order : new ObjectMapper().readTree(json)) {
        customers.add(new CustomerId(order.get("userId").asText()));
      }
      return customers;
    }
  }
}
