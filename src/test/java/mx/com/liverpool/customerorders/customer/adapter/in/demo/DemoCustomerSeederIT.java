package mx.com.liverpool.customerorders.customer.adapter.in.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import mx.com.liverpool.customerorders.RunningApplication;
import mx.com.liverpool.customerorders.contract.model.CustomerDto;
import mx.com.liverpool.customerorders.contract.model.CustomerPageDto;
import mx.com.liverpool.customerorders.contract.model.ShippingAddressDto;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageCustomers;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageShippingAddresses;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * La siembra de los clientes de la demo contra MongoDB real, vista desde el API.
 *
 * <p>Usa el contexto que comparten las pruebas de integración, que no activa el perfil
 * {@code demo}, así que siembra a mano. Cada prueba empieza sin clientes, sin pedidos, sin
 * historial de sincronizaciones y sin candados.
 */
@RunningApplication
class DemoCustomerSeederIT {

  private static final String JORGE = "12665a1b2c3d4e5f6a7b8c9d0e";
  private static final String VALERIA = "e3b8a7d2-5c41-4f9e-8a6b-2d7c9f1e0a53";
  private static final List<String> COLLECTIONS =
      List.of("customers", "orders", "sync_runs", "shedlock");

  @Autowired
  private TestRestTemplate rest;

  @Autowired
  private MongoTemplate mongoTemplate;

  @Autowired
  private ManageCustomers customers;

  @Autowired
  private ManageShippingAddresses shippingAddresses;

  private DemoCustomerSeeder seeder;

  @BeforeEach
  void startFromScratch() {
    COLLECTIONS.forEach(collection -> mongoTemplate.remove(new Query(), collection));
    seeder = new DemoCustomerSeeder(customers, shippingAddresses, DemoCustomers.all());
  }

  @Test
  void seedsTheDemoCustomersOnlyOnce() {
    assertThat(seeder.seed()).isEqualTo(6);
    assertThat(seeder.seed()).isZero();

    assertThat(get("/api/v1/customers?size=20", CustomerPageDto.class).getContent())
        .extracting(CustomerDto::getUserId)
        .containsExactlyElementsOf(
            DemoCustomers.all().stream().map(customer -> customer.customerId().value()).toList());
    assertThat(get("/api/v1/customers/" + JORGE, CustomerDto.class).getAddresses())
        .extracting(ShippingAddressDto::getStreet, ShippingAddressDto::getIsDefault)
        .containsExactly(tuple("Avenida Constitución", true), tuple("Calle Padre Mier", false));
  }

  @Test
  void theFirstSynchronizationGivesThemTheirOrders() {
    seeder.seed();

    ResponseEntity<String> sync = exchange(HttpMethod.POST, "/api/v1/sync", String.class);

    assertThat(sync.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(get("/api/v1/customers/" + JORGE, CustomerDto.class).getOrders())
        .containsExactly("301009163489");
    assertThat(get("/api/v1/customers/" + VALERIA, CustomerDto.class).getOrders()).isEmpty();
  }

  private <T> T get(String path, Class<T> type) {
    ResponseEntity<T> response = exchange(HttpMethod.GET, path, type);
    assertThat(response.getStatusCode()).as("GET %s", path).isEqualTo(HttpStatus.OK);
    return response.getBody();
  }

  private <T> ResponseEntity<T> exchange(HttpMethod method, String path, Class<T> type) {
    HttpHeaders headers = new HttpHeaders();
    headers.set("X-API-Key", RunningApplication.API_KEY);
    return rest.exchange(path, method, new HttpEntity<>(headers), type);
  }
}
