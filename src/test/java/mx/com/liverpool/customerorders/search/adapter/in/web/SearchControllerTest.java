package mx.com.liverpool.customerorders.search.adapter.in.web;

import static mx.com.liverpool.customerorders.order.OrderFixtures.MARIA;
import static mx.com.liverpool.customerorders.order.OrderFixtures.PHYSICAL_STORE;
import static mx.com.liverpool.customerorders.order.OrderFixtures.TOLUCA_CUSTOMER;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITHOUT_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITH_DETAIL;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.matchesContract;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.responseMatchesContract;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import mx.com.liverpool.customerorders.search.application.InMemorySearchProjection;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import mx.com.liverpool.customerorders.search.domain.SearchableItem;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ApiKeyAuthenticationFilter;
import mx.com.liverpool.customerorders.shared.config.SecurityConfig;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * La búsqueda flexible por HTTP con la cadena de seguridad real, revisada contra el contrato.
 *
 * <p>Qué coincide con qué lo decide MongoDB Atlas Search y lo prueba {@code SearchIT}; aquí la
 * proyección en memoria devuelve lo que cada prueba le prepara y registra la búsqueda recibida.
 */
@WebMvcTest(controllers = SearchController.class)
@Import({SecurityConfig.class, SearchWebTestConfiguration.class})
@TestPropertySource(properties = "app.security.api-key=" + SearchWebTestConfiguration.API_KEY)
class SearchControllerTest {

  private static final String ORDERS = "/api/v1/orders/search";
  private static final String ITEMS = "/api/v1/items/search";
  private static final LocalDate DECEMBER_6 = LocalDate.of(2025, 12, 6);

  private static final SearchableOrder SANTA_FE =
      new SearchableOrder(WITH_DETAIL, MARIA, SalesChannel.ONLINE, DECEMBER_6, "L SANTA FE");

  private static final SearchableItem PANTALON =
      new SearchableItem(
          "3010091676-1132351437",
          "1132351437",
          "Pantalón Levi´s",
          3,
          "Compra en línea",
          WITH_DETAIL);

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private InMemorySearchProjection projection;

  @BeforeEach
  void startWithAnEmptyProjection() {
    projection.clear();
  }

  @Test
  void answersTheOrdersFoundWithoutTheirItems() throws Exception {
    projection.willFind(List.of(SANTA_FE), List.of());

    mockMvc
        .perform(search(ORDERS).param("storeName", "Santa Fé"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.results.length()").value(1))
        .andExpect(jsonPath("$.results[0].orderRef").value("3010091676"))
        .andExpect(jsonPath("$.results[0].userId").value(MARIA.value()))
        .andExpect(jsonPath("$.results[0].salesChannel").value("online"))
        .andExpect(jsonPath("$.results[0].orderStatus").value("2025-12-06"))
        .andExpect(jsonPath("$.results[0].storeName").value("L SANTA FE"))
        .andExpect(jsonPath("$.results[0].items").doesNotExist())
        .andExpect(matchesContract());
  }

  @Test
  void searchesWithTheNormalizedTextAndTenResultsByDefault() throws Exception {
    mockMvc.perform(search(ORDERS).param("storeName", "  Santa Fé ")).andExpect(status().isOk());

    assertThat(projection.searches()).containsExactly(OrderSearch.of(null, null, "santa fe", 10));
  }

  @Test
  void combinesTheParametersAndAnswersNoMoreThanTheLimit() throws Exception {
    SearchableOrder sameStore =
        new SearchableOrder(WITHOUT_DETAIL, MARIA, SalesChannel.ONLINE, DECEMBER_6, "L SANTA FE");
    projection.willFind(List.of(SANTA_FE, sameStore), List.of());

    mockMvc
        .perform(
            search(ORDERS)
                .param("orderRef", "3010-0916")
                .param("orderStatus", "06/12")
                .param("storeName", "santa")
                .param("limit", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.results[*].orderRef").value(contains("3010091676")))
        .andExpect(matchesContract());

    assertThat(projection.searches())
        .containsExactly(OrderSearch.of("3010-0916", "06/12", "santa", 1));
  }

  @Test
  void ordersFromPhysicalStoresSayPhysical() throws Exception {
    SearchableOrder toluca =
        new SearchableOrder(
            PHYSICAL_STORE,
            TOLUCA_CUSTOMER,
            SalesChannel.PHYSICAL_STORE,
            LocalDate.of(2025, 12, 8),
            "Liverpool Galerías Toluca");
    projection.willFind(List.of(toluca), List.of());

    mockMvc
        .perform(search(ORDERS).param("storeName", "toluca"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.results[0].salesChannel").value("physical"))
        .andExpect(matchesContract());
  }

  @Test
  void anOrderWithoutEstimatedDeliveryDateComesWithNullOrderStatus() throws Exception {
    SearchableOrder withoutDate =
        new SearchableOrder(WITH_DETAIL, MARIA, SalesChannel.ONLINE, null, "L SANTA FE");
    projection.willFind(List.of(withoutDate), List.of());

    mockMvc
        .perform(search(ORDERS).param("orderRef", "3010091676"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.results[0].orderStatus").value(nullValue()))
        .andExpect(matchesContract());
  }

  @Test
  void answersTheItemsFoundWithTheNumberOfTheirOrder() throws Exception {
    projection.willFind(List.of(), List.of(PANTALON));

    mockMvc
        .perform(search(ITEMS).param("displayName", "Levi's"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.results.length()").value(1))
        .andExpect(jsonPath("$.results[0].itemId").value("3010091676-1132351437"))
        .andExpect(jsonPath("$.results[0].skuId").value("1132351437"))
        .andExpect(jsonPath("$.results[0].displayName").value("Pantalón Levi´s"))
        .andExpect(jsonPath("$.results[0].quantity").value(3))
        .andExpect(jsonPath("$.results[0].deliveryStatus").value("Compra en línea"))
        .andExpect(jsonPath("$.results[0].orderRef").value("3010091676"))
        .andExpect(matchesContract());

    assertThat(projection.searches()).containsExactly(ItemSearch.of("levis", null));
  }

  @Test
  void searchesWithoutMatchesAnswerAnEmptyList() throws Exception {
    mockMvc
        .perform(search(ITEMS).param("displayName", "zelda"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.results").isEmpty())
        .andExpect(matchesContract());
  }

  @Test
  void requiresAtLeastOneOrderParameter() throws Exception {
    mockMvc
        .perform(search(ORDERS).param("limit", "5"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.invalidFields[0].field").value("orderRef"))
        .andExpect(
            jsonPath("$.invalidFields[0].message")
                .value("Hace falta al menos uno de orderRef, orderStatus y storeName."))
        .andExpect(matchesContract());

    assertThat(projection.searches()).isEmpty();
  }

  @Test
  void rejectsTextsWithoutLettersNorNumbers() throws Exception {
    mockMvc
        .perform(search(ORDERS).param("storeName", "--"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.invalidFields[0].field").value("storeName"))
        .andExpect(
            jsonPath("$.invalidFields[0].message")
                .value("Debe tener al menos una letra o un número."))
        .andExpect(matchesContract());
  }

  @Test
  void rejectsTextsOfOneCharacter() throws Exception {
    mockMvc
        .perform(search(ORDERS).param("orderRef", "3"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.invalidFields[0].field").value("orderRef"))
        .andExpect(responseMatchesContract());
  }

  @Test
  void requiresTheItemName() throws Exception {
    mockMvc
        .perform(search(ITEMS))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.invalidFields[0].field").value("displayName"))
        .andExpect(jsonPath("$.invalidFields[0].message").value("Es obligatorio."))
        .andExpect(responseMatchesContract());
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "51"})
  void rejectsLimitsOutOfRange(String limit) throws Exception {
    mockMvc
        .perform(search(ITEMS).param("displayName", "levis").param("limit", limit))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.invalidFields[0].field").value("limit"))
        .andExpect(responseMatchesContract());

    assertThat(projection.searches()).isEmpty();
  }

  @Test
  void requiresTheApiKey() throws Exception {
    mockMvc
        .perform(get(ORDERS).param("storeName", "santa"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("API_KEY_MISSING"))
        .andExpect(responseMatchesContract());

    assertThat(projection.searches()).isEmpty();
  }

  private static MockHttpServletRequestBuilder search(String path) {
    return get(path)
        .header(ApiKeyAuthenticationFilter.HEADER_NAME, SearchWebTestConfiguration.API_KEY);
  }
}
