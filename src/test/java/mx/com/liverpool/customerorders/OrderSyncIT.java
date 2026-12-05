package mx.com.liverpool.customerorders;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import mx.com.liverpool.customerorders.contract.model.CustomerDto;
import mx.com.liverpool.customerorders.contract.model.OrderDto;
import mx.com.liverpool.customerorders.contract.model.OrderPageDto;
import mx.com.liverpool.customerorders.contract.model.SyncRunDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;

/**
 * El criterio de terminado de la Fase 4, de punta a punta: tras sincronizar con la copia JSON del
 * sistema de pedidos, María muestra sus tres pedidos y los artículos sin detalle salen marcados.
 *
 * <p>Usa la aplicación completa con MongoDB real. Cada prueba empieza sin clientes, sin pedidos,
 * sin historial de sincronizaciones y sin candados.
 */
@RunningApplication
class OrderSyncIT {

  private static final String MARIA = "75c97531-abf5-4524-8107-90aa48d08efc";
  private static final String JORGE = "12665a1b2c3d4e5f6a7b8c9d0e";
  private static final List<String> MARIA_ORDERS =
      List.of("3010091676", "30100916760987", "632005897");
  private static final List<String> COLLECTIONS =
      List.of("customers", "orders", "sync_runs", "shedlock");

  @Autowired
  private TestRestTemplate rest;

  @Autowired
  private MongoTemplate mongoTemplate;

  @BeforeEach
  void startFromScratch() {
    COLLECTIONS.forEach(collection -> mongoTemplate.remove(new Query(), collection));
  }

  @Test
  void afterSynchronizingMariaShowsHerThreeOrders() {
    register(MARIA, "maria.hernandez@example.com");

    ResponseEntity<SyncRunDto> sync = synchronize();

    assertThat(sync.getStatusCode()).isEqualTo(HttpStatus.OK);
    SyncRunDto run = sync.getBody();
    assertThat(run).isNotNull();
    assertThat(run.getOrdersReceived()).isEqualTo(8);
    assertThat(run.getInserted()).isEqualTo(8);
    assertThat(run.getSkipped()).isZero();
    assertThat(run.getItemsWithoutDetail()).isEqualTo(3);
    assertThat(get("/api/v1/customers/" + MARIA, CustomerDto.class).getOrders())
        .containsExactlyElementsOf(MARIA_ORDERS);
    assertThat(get("/api/v1/customers/" + MARIA + "/orders", OrderPageDto.class).getContent())
        .extracting(OrderDto::getOrderRef)
        .containsExactlyElementsOf(MARIA_ORDERS);
  }

  @ParameterizedTest
  @ValueSource(strings = {"30100916760987", "632005897"})
  void itemsThatTheOrderSystemDoesNotDescribeShowNoDetail(String orderRef) {
    synchronize();

    OrderDto order = get("/api/v1/orders/" + orderRef, OrderDto.class);

    assertThat(order.getUserId()).isEqualTo(MARIA);
    assertThat(order.getItems())
        .isNotEmpty()
        .allSatisfy(
            item -> {
              assertThat(item.getDetailAvailable()).isFalse();
              assertThat(item.getQuantity()).isNull();
              assertThat(item.getDisplayName()).isNull();
              assertThat(item.getDeliveryStatus()).isNull();
            });
  }

  @Test
  void customersRegisteredAfterTheSynchronizationGetTheirOrdersRightAway() {
    synchronize();

    ResponseEntity<CustomerDto> created = register(JORGE, "jorge.ramirez@example.com");

    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(created.getBody()).isNotNull();
    assertThat(created.getBody().getOrders()).containsExactly("301009163489");
  }

  @Test
  void repeatingTheSynchronizationChangesNoOrderAndNoCustomer() {
    register(MARIA, "maria.hernandez@example.com");
    synchronize();

    SyncRunDto second = synchronize().getBody();

    assertThat(second).isNotNull();
    assertThat(second.getInserted() + second.getUpdated() + second.getDeleted()).isZero();
    ResponseEntity<CustomerDto> maria =
        exchange(HttpMethod.GET, "/api/v1/customers/" + MARIA, null, CustomerDto.class);
    assertThat(maria.getHeaders().getETag())
        .as("solo la primera sincronización cambió a María")
        .isEqualTo("\"1\"");
  }

  private ResponseEntity<CustomerDto> register(String userId, String email) {
    String customer =
        """
        {"userId": "%s", "firstName": "Cliente", "paternalLastName": "Prueba", "email": "%s"}
        """
            .formatted(userId, email);
    return exchange(HttpMethod.POST, "/api/v1/customers", customer, CustomerDto.class);
  }

  private ResponseEntity<SyncRunDto> synchronize() {
    return exchange(HttpMethod.POST, "/api/v1/sync", null, SyncRunDto.class);
  }

  private <T> T get(String path, Class<T> type) {
    ResponseEntity<T> response = exchange(HttpMethod.GET, path, null, type);
    assertThat(response.getStatusCode()).as("GET %s", path).isEqualTo(HttpStatus.OK);
    return response.getBody();
  }

  private <T> ResponseEntity<T> exchange(
      HttpMethod method, String path, @Nullable String body, Class<T> type) {
    HttpHeaders headers = new HttpHeaders();
    headers.set("X-API-Key", RunningApplication.API_KEY);
    headers.setContentType(MediaType.APPLICATION_JSON);
    return rest.exchange(path, method, new HttpEntity<>(body, headers), type);
  }
}
