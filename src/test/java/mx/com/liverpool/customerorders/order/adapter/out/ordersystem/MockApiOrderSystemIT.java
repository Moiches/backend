package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.status;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.MockApiOrderSystem.ITEMS_PATH;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.MockApiOrderSystem.ORDERS_PATH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.List;
import mx.com.liverpool.customerorders.order.RealOrderRecords;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystemException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * El adaptador de mockapi contra un servidor HTTP de verdad, WireMock: paginación, reintentos,
 * timeouts y circuit breaker.
 *
 * <p>Los reintentos son los de {@code application.yaml} con una espera de 10 ms para que las
 * pruebas no tarden.
 */
class MockApiOrderSystemIT {

  @RegisterExtension
  static final WireMockExtension mockapi =
      WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

  private static final String API = "/api/v1";
  private static final int PAGE_SIZE = 100;
  private static final int MAX_PAGES = 100;
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(2);

  private final CircuitBreaker neverOpens =
      CircuitBreaker.ofDefaults(MockApiOrderSystem.RESILIENCE_INSTANCE);

  @BeforeEach
  void startWithoutStubs() {
    mockapi.resetAll();
  }

  @Test
  void downloadsPageByPageUntilAnIncompleteOrEmptyPage() {
    stubPages(ORDERS_PATH, RealOrderRecords.orders(), 4);
    stubPages(ITEMS_PATH, RealOrderRecords.items(), 4);

    DownloadedOrders downloaded = orderSystem(4, MAX_PAGES, READ_TIMEOUT, neverOpens).download();

    assertThat(downloaded.orders()).hasSize(8);
    assertThat(downloaded)
        .isEqualTo(
            new AntiCorruptionLayer(new SimpleMeterRegistry())
                .translate(RealOrderRecords.orders(), RealOrderRecords.items()));
    // 8 pedidos: 4, 4 y una página vacía. 11 detalles: 4, 4 y 3.
    mockapi.verify(3, requestsTo(ORDERS_PATH));
    mockapi.verify(3, requestsTo(ITEMS_PATH));
  }

  @ParameterizedTest
  @ValueSource(ints = {429, 500, 502, 503, 504})
  void retriesPassingFailures(int failure) {
    mockapi.stubFor(
        get(urlPathEqualTo(API + ORDERS_PATH))
            .inScenario("falla pasajera")
            .whenScenarioStateIs(Scenario.STARTED)
            .willReturn(status(failure))
            .willSetStateTo("recuperado"));
    mockapi.stubFor(
        get(urlPathEqualTo(API + ORDERS_PATH))
            .inScenario("falla pasajera")
            .whenScenarioStateIs("recuperado")
            .willReturn(okJson(json(RealOrderRecords.orders()))));
    stubPages(ITEMS_PATH, RealOrderRecords.items(), PAGE_SIZE);

    assertThat(orderSystem().download().orders()).hasSize(8);
    mockapi.verify(2, requestsTo(ORDERS_PATH));
  }

  @ParameterizedTest
  @ValueSource(ints = {400, 401, 403, 404})
  void doesNotRetryWhatRepeatingWillNotFix(int failure) {
    mockapi.stubFor(get(urlPathEqualTo(API + ORDERS_PATH)).willReturn(status(failure)));

    assertThatThrownBy(() -> orderSystem().download())
        .isInstanceOf(OrderSystemException.class)
        .hasMessage("mockapi respondió " + failure + " en /pedidos.");
    mockapi.verify(1, requestsTo(ORDERS_PATH));
  }

  @Test
  void givesUpAfterFourAttempts() {
    mockapi.stubFor(get(urlPathEqualTo(API + ORDERS_PATH)).willReturn(status(503)));

    assertThatThrownBy(() -> orderSystem().download())
        .isInstanceOf(OrderSystemException.class)
        .hasMessage("mockapi respondió 503 en /pedidos.");
    mockapi.verify(4, requestsTo(ORDERS_PATH));
    mockapi.verify(0, requestsTo(ITEMS_PATH));
  }

  @Test
  void retriesAnAnswerThatTakesTooLongAndThenGivesUp() {
    mockapi.stubFor(
        get(urlPathEqualTo(API + ORDERS_PATH))
            .willReturn(okJson(json(RealOrderRecords.orders())).withFixedDelay(1_000)));
    MockApiOrderSystem impatient =
        orderSystem(PAGE_SIZE, MAX_PAGES, Duration.ofMillis(200), neverOpens);

    assertThatThrownBy(impatient::download)
        .isInstanceOf(OrderSystemException.class)
        .hasMessage("mockapi no respondió en /pedidos.")
        .hasCauseInstanceOf(ResourceAccessException.class);
    mockapi.verify(4, requestsTo(ORDERS_PATH));
  }

  @Test
  void rejectsAnAnswerWithoutListOfRecords() {
    mockapi.stubFor(
        get(urlPathEqualTo(API + ORDERS_PATH)).willReturn(okJson("{\"message\":\"Not found\"}")));

    assertThatThrownBy(() -> orderSystem().download())
        .isInstanceOf(OrderSystemException.class)
        .hasMessage("mockapi respondió /pedidos sin una lista de registros.");
    mockapi.verify(1, requestsTo(ORDERS_PATH));
  }

  @Test
  void rejectsAnAnswerThatIsNotJson() {
    mockapi.stubFor(
        get(urlPathEqualTo(API + ORDERS_PATH)).willReturn(okJson("[{\"orderRef\": \"30100")));

    assertThatThrownBy(() -> orderSystem().download())
        .isInstanceOf(OrderSystemException.class)
        .hasMessage("La respuesta de mockapi en /pedidos no se pudo leer.");
    mockapi.verify(1, requestsTo(ORDERS_PATH));
  }

  @Test
  void failsWhenThereAreMoreFullPagesThanAllowed() {
    stubPages(ORDERS_PATH, RealOrderRecords.orders(), 2);

    assertThatThrownBy(() -> orderSystem(2, 3, READ_TIMEOUT, neverOpens).download())
        .isInstanceOf(OrderSystemException.class)
        .hasMessage("mockapi devolvió más de 3 páginas llenas de /pedidos.");
    mockapi.verify(3, requestsTo(ORDERS_PATH));
  }

  @Test
  void stopsCallingWhileTheCircuitIsOpen() {
    mockapi.stubFor(get(urlPathEqualTo(API + ORDERS_PATH)).willReturn(status(503)));
    CircuitBreaker opensAfterTwoFailures =
        CircuitBreaker.of(
            MockApiOrderSystem.RESILIENCE_INSTANCE,
            CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMinutes(1))
                .build());
    MockApiOrderSystem orderSystem =
        orderSystem(PAGE_SIZE, MAX_PAGES, READ_TIMEOUT, opensAfterTwoFailures);

    assertThatThrownBy(orderSystem::download)
        .isInstanceOf(OrderSystemException.class)
        .hasMessage("El circuit breaker hacia mockapi está abierto; no se llamó a /pedidos.");
    assertThatThrownBy(orderSystem::download).isInstanceOf(OrderSystemException.class);
    assertThat(opensAfterTwoFailures.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    mockapi.verify(2, requestsTo(ORDERS_PATH));
  }

  @Test
  void rejectsPagesSmallerThanOneRecord() {
    assertThatThrownBy(() -> orderSystem(0, MAX_PAGES, READ_TIMEOUT, neverOpens))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static MockApiOrderSystem orderSystem() {
    return orderSystem(
        PAGE_SIZE,
        MAX_PAGES,
        READ_TIMEOUT,
        CircuitBreaker.ofDefaults(MockApiOrderSystem.RESILIENCE_INSTANCE));
  }

  private static MockApiOrderSystem orderSystem(
      int pageSize, int maxPages, Duration readTimeout, CircuitBreaker circuitBreaker) {
    RestClient restClient =
        MockApiOrderSystem.restClient(
            RestClient.builder(), mockapi.baseUrl() + API, CONNECT_TIMEOUT, readTimeout);
    return new MockApiOrderSystem(
        restClient,
        retry(),
        circuitBreaker,
        pageSize,
        maxPages,
        new AntiCorruptionLayer(new SimpleMeterRegistry()));
  }

  private static Retry retry() {
    return Retry.of(
        MockApiOrderSystem.RESILIENCE_INSTANCE,
        RetryConfig.custom()
            .maxAttempts(4)
            .waitDuration(Duration.ofMillis(10))
            .retryExceptions(
                ResourceAccessException.class,
                HttpServerErrorException.class,
                HttpClientErrorException.TooManyRequests.class)
            .build());
  }

  /** Sirve los registros en páginas como mockapi: la que pasa del final es una lista vacía. */
  private static void stubPages(String path, List<JsonNode> records, int pageSize) {
    int pages = records.size() / pageSize + 1;
    for (int page = 1; page <= pages; page++) {
      int from = Math.min((page - 1) * pageSize, records.size());
      int to = Math.min(page * pageSize, records.size());
      mockapi.stubFor(
          get(urlPathEqualTo(API + path))
              .withQueryParam("page", equalTo(String.valueOf(page)))
              .withQueryParam("limit", equalTo(String.valueOf(pageSize)))
              .willReturn(okJson(json(records.subList(from, to)))));
    }
  }

  private static String json(List<JsonNode> records) {
    ArrayNode array = JsonNodeFactory.instance.arrayNode();
    array.addAll(records);
    return array.toString();
  }

  private static RequestPatternBuilder requestsTo(String path) {
    return getRequestedFor(urlPathEqualTo(API + path));
  }
}
