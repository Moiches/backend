package mx.com.liverpool.customerorders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.List;
import java.util.stream.Stream;
import mx.com.liverpool.customerorders.contract.model.ItemSearchResponseDto;
import mx.com.liverpool.customerorders.contract.model.ItemSearchResultDto;
import mx.com.liverpool.customerorders.contract.model.OrderSearchResponseDto;
import mx.com.liverpool.customerorders.contract.model.OrderSummaryDto;
import mx.com.liverpool.customerorders.search.adapter.out.mongo.SearchIndexCatchUp;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
 * El criterio de terminado de la Fase 5, de punta a punta: tras sincronizar con la copia JSON del
 * sistema de pedidos, cada caso de búsqueda de la sección 6 del plan devuelve lo esperado y en
 * orden, contra MongoDB Atlas Local.
 *
 * <p>Sincroniza una sola vez, antes de todas las pruebas, y espera a que MongoDB Search indexe la
 * proyección que esa sincronización reconstruyó.
 */
@RunningApplication
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SearchIT {

  private static final String ORDERS = "/api/v1/orders/search?";
  private static final String ITEMS = "/api/v1/items/search?";

  @Autowired
  private TestRestTemplate rest;

  @Autowired
  private MongoTemplate mongoTemplate;

  @Autowired
  private MeterRegistry meterRegistry;

  @BeforeAll
  void synchronizeTheOrdersAndWaitForTheIndexes() {
    mongoTemplate.remove(new Query(), "shedlock");

    ResponseEntity<String> sync = exchange(HttpMethod.POST, "/api/v1/sync", String.class);

    assertThat(sync.getStatusCode()).isEqualTo(HttpStatus.OK);
    SearchIndexCatchUp.awaitIndexes(mongoTemplate);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("orderSearches")
  void findsTheOrdersOfEachCase(String query, List<String> orderRefs) {
    OrderSearchResponseDto found = search(ORDERS + query, OrderSearchResponseDto.class);

    assertThat(found.getResults())
        .extracting(OrderSummaryDto::getOrderRef)
        .containsExactlyElementsOf(orderRefs);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("itemSearches")
  void findsTheItemsOfEachCase(String query, List<String> displayNames) {
    ItemSearchResponseDto found = search(ITEMS + query, ItemSearchResponseDto.class);

    assertThat(found.getResults())
        .extracting(ItemSearchResultDto::getDisplayName)
        .containsExactlyElementsOf(displayNames);
  }

  @Test
  void eachItemComesWithTheNumberOfItsOrder() {
    ItemSearchResponseDto found = search(ITEMS + "displayName=levis", ItemSearchResponseDto.class);

    assertThat(found.getResults())
        .extracting(ItemSearchResultDto::getOrderRef)
        .containsExactly("20251208711700070401", "3010091676");
  }

  @Test
  void answersNoMoreThanTheLimit() {
    OrderSearchResponseDto found =
        search(ORDERS + "orderStatus=2025-12&limit=2", OrderSearchResponseDto.class);

    assertThat(found.getResults())
        .extracting(OrderSummaryDto::getOrderRef)
        .containsExactly("20251216366900020031", "301009163489");
  }

  @Test
  void measuresEachSearchByTypeAndOutcome() {
    Timer empty =
        meterRegistry
            .get("search.queries")
            .tag("type", "orders")
            .tag("outcome", "empty")
            .timer();
    long before = empty.count();

    search(ORDERS + "orderStatus=2025-12-07", OrderSearchResponseDto.class);

    assertThat(empty.count()).isEqualTo(before + 1);
  }

  static Stream<Arguments> orderSearches() {
    return Stream.of(
        arguments("storeName=angelopolis", List.of("20251208711600070401")),
        arguments("storeName=santa fe", List.of("3010091676", "30100916760987")),
        arguments("storeName=monterey", List.of("301009163489", "632005897")),
        arguments("storeName=monterrey&orderStatus=2025-12", List.of("301009163489")),
        arguments("orderRef=3010091676", List.of("3010091676", "30100916760987")),
        arguments("orderRef=2025120871170", List.of("20251208711700070401")),
        arguments(
            "orderStatus=2025-12",
            List.of(
                "20251216366900020031",
                "301009163489",
                "3010091676",
                "30100916760987",
                "4550129455")),
        arguments("orderStatus=06/12", List.of("301009163489", "3010091676", "30100916760987")),
        arguments("orderStatus=2025-12-07", List.of()));
  }

  static Stream<Arguments> itemSearches() {
    return Stream.of(
        arguments("displayName=levis", List.of("Playera cabellero Levi´s", "Pantalón Levi´s")),
        arguments("displayName=playstation", List.of("Play Station 5")),
        arguments("displayName=caballero", List.of("Playera cabellero Levi´s")),
        arguments("displayName=celular", List.of("Celula iPhone 14")),
        arguments("displayName=breath", List.of("Zelda: Breathe of the Wild")),
        arguments("displayName=pantalon,", List.of("Pantalón Levi´s")));
  }

  private <T> T search(String pathAndQuery, Class<T> type) {
    ResponseEntity<T> response = exchange(HttpMethod.GET, pathAndQuery, type);
    assertThat(response.getStatusCode()).as("GET %s", pathAndQuery).isEqualTo(HttpStatus.OK);
    return response.getBody();
  }

  private <T> ResponseEntity<T> exchange(HttpMethod method, String pathAndQuery, Class<T> type) {
    HttpHeaders headers = new HttpHeaders();
    headers.set("X-API-Key", RunningApplication.API_KEY);
    return rest.exchange(pathAndQuery, method, new HttpEntity<>(headers), type);
  }
}
