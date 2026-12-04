package mx.com.liverpool.customerorders.customer;

import static mx.com.liverpool.customerorders.customer.CustomerFixtures.MARIA;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import mx.com.liverpool.customerorders.RunningApplication;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ApiKeyAuthenticationFilter;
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
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;

/** El API de clientes de punta a punta: HTTP, seguridad, casos de uso y MongoDB real. */
@RunningApplication
class CustomerApiIT {

  private static final String CUSTOMERS = "/api/v1/customers";
  private static final String MARIA_PATH = CUSTOMERS + "/" + MARIA.value();
  private static final String ADDRESSES = MARIA_PATH + "/addresses";

  private static final String MARIA_JSON =
      """
      {
        "userId": "75c97531-abf5-4524-8107-90aa48d08efc",
        "firstName": "María",
        "paternalLastName": "Hernández",
        "maternalLastName": "López",
        "email": "maria.hernandez@example.com"
      }
      """;

  private static final String CHANGES_JSON =
      """
      {
        "firstName": "María José",
        "paternalLastName": "Hernández",
        "email": "mj.hernandez@example.com"
      }
      """;

  private static final String ADDRESS_JSON =
      """
      {
        "street": "Calle Durazno",
        "exteriorNumber": "27",
        "neighborhood": "Las Águilas",
        "postalCode": "01710",
        "municipality": "Álvaro Obregón",
        "city": "Ciudad de México",
        "state": "Ciudad de México"
      }
      """;

  @Autowired
  private TestRestTemplate rest;

  @Autowired
  private MongoTemplate mongoTemplate;

  @BeforeEach
  void startWithoutCustomers() {
    mongoTemplate.remove(new Query(), "customers");
  }

  @Test
  void managesCustomerWithItsAddressesAndVersions() {
    ResponseEntity<String> created = send(HttpMethod.POST, CUSTOMERS, MARIA_JSON, null);
    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(created.getHeaders().getETag()).isEqualTo("\"0\"");

    ResponseEntity<String> address = send(HttpMethod.POST, ADDRESSES, ADDRESS_JSON, null);
    assertThat(address.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(JsonPath.<Boolean>read(address.getBody(), "$.isDefault")).isTrue();

    ResponseEntity<String> read = send(HttpMethod.GET, MARIA_PATH, null, null);
    assertThat(read.getHeaders().getETag()).isEqualTo("\"1\"");
    assertThat(JsonPath.<Integer>read(read.getBody(), "$.addresses.length()")).isEqualTo(1);

    ResponseEntity<String> updated = send(HttpMethod.PUT, MARIA_PATH, CHANGES_JSON, "\"1\"");
    assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(updated.getHeaders().getETag()).isEqualTo("\"2\"");

    ResponseEntity<String> stale = send(HttpMethod.PUT, MARIA_PATH, CHANGES_JSON, "\"1\"");
    assertThat(stale.getStatusCode()).isEqualTo(HttpStatus.PRECONDITION_FAILED);

    ResponseEntity<String> deleted = send(HttpMethod.DELETE, MARIA_PATH, null, null);
    assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(send(HttpMethod.GET, MARIA_PATH, null, null).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void simultaneousAdditionsNeitherExceedTheLimitNorLoseAddresses() throws Exception {
    send(HttpMethod.POST, CUSTOMERS, MARIA_JSON, null);
    int requests = Customer.MAX_SHIPPING_ADDRESSES + 4;

    List<HttpStatusCode> statuses = addAddressesAtOnce(requests);

    String saved = send(HttpMethod.GET, ADDRESSES, null, null).getBody();
    List<Boolean> defaults = JsonPath.read(saved, "$[*].isDefault");
    long created = statuses.stream().filter(HttpStatus.CREATED::equals).count();
    assertThat(statuses)
        .isSubsetOf(HttpStatus.CREATED, HttpStatus.CONFLICT, HttpStatus.SERVICE_UNAVAILABLE);
    // Cada 201 dejó exactamente una dirección: ningún cambio pisó a otro.
    assertThat(defaults)
        .hasSize((int) created)
        .hasSizeLessThanOrEqualTo(Customer.MAX_SHIPPING_ADDRESSES)
        .containsOnlyOnce(true);
  }

  private List<HttpStatusCode> addAddressesAtOnce(int requests) throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(requests);
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<HttpStatusCode>> responses = new ArrayList<>();
      for (int i = 0; i < requests; i++) {
        responses.add(
            executor.submit(
                () -> {
                  start.await();
                  return send(HttpMethod.POST, ADDRESSES, ADDRESS_JSON, null).getStatusCode();
                }));
      }
      start.countDown();
      List<HttpStatusCode> statuses = new ArrayList<>();
      for (Future<HttpStatusCode> response : responses) {
        statuses.add(response.get(30, TimeUnit.SECONDS));
      }
      return statuses;
    } finally {
      executor.shutdownNow();
    }
  }

  private ResponseEntity<String> send(
      HttpMethod method, String path, @Nullable String json, @Nullable String ifMatch) {
    HttpHeaders headers = new HttpHeaders();
    headers.set(ApiKeyAuthenticationFilter.HEADER_NAME, RunningApplication.API_KEY);
    if (json != null) {
      headers.setContentType(MediaType.APPLICATION_JSON);
    }
    if (ifMatch != null) {
      headers.setIfMatch(ifMatch);
    }
    return rest.exchange(path, method, new HttpEntity<>(json, headers), String.class);
  }
}
