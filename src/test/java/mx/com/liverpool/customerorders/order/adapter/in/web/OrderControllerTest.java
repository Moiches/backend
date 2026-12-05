package mx.com.liverpool.customerorders.order.adapter.in.web;

import static mx.com.liverpool.customerorders.order.OrderFixtures.MARIA;
import static mx.com.liverpool.customerorders.order.OrderFixtures.physicalStore;
import static mx.com.liverpool.customerorders.order.OrderFixtures.singleItem;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withDetail;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withoutDetail;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.matchesContract;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.responseMatchesContract;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ApiKeyAuthenticationFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Un pedido por HTTP, con y sin el detalle de sus artículos, revisado contra el contrato. */
@OrderWebMvcTest
class OrderControllerTest {

  private static final String ORDERS = "/api/v1/orders/";

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private InMemoryOrderRepository orders;

  @BeforeEach
  void startWithTheOrdersOfTheOrderSystem() {
    orders.clear();
    orders.replaceAll(List.of(withDetail(), withoutDetail(), singleItem(), physicalStore()));
  }

  @Test
  void answersTheOrderWithTheDetailOfItsItems() throws Exception {
    getOrder("3010091676")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orderRef").value("3010091676"))
        .andExpect(jsonPath("$.userId").value(MARIA.value()))
        .andExpect(jsonPath("$.salesChannel").value("online"))
        .andExpect(jsonPath("$.orderStatus").value("2025-12-06"))
        .andExpect(jsonPath("$.storeName").value("L SANTA FE"))
        .andExpect(jsonPath("$.items.length()").value(2))
        .andExpect(jsonPath("$.items[0].itemId").value("3010091676-1132351437"))
        .andExpect(jsonPath("$.items[0].skuId").value("1132351437"))
        .andExpect(jsonPath("$.items[0].quantity").value(3))
        .andExpect(jsonPath("$.items[0].displayName").value("Pantalón Levi´s"))
        .andExpect(jsonPath("$.items[0].deliveryStatus").value("Compra en línea"))
        .andExpect(jsonPath("$.items[0].detailAvailable").value(true))
        .andExpect(matchesContract());
  }

  @ParameterizedTest
  @ValueSource(strings = {"30100916760987", "632005897"})
  void itemsWithoutDetailComeWithoutQuantityNameOrStatus(String orderRef) throws Exception {
    getOrder(orderRef)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items").isNotEmpty())
        .andExpect(jsonPath("$.items[*].detailAvailable").value(everyItem(is(false))))
        .andExpect(jsonPath("$.items[*].quantity").value(everyItem(nullValue())))
        .andExpect(jsonPath("$.items[*].displayName").value(everyItem(nullValue())))
        .andExpect(jsonPath("$.items[*].deliveryStatus").value(everyItem(nullValue())))
        .andExpect(matchesContract());
  }

  @Test
  void ordersFromPhysicalStoresSayPhysical() throws Exception {
    getOrder("20251216366900020031")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.salesChannel").value("physical"))
        .andExpect(jsonPath("$.storeName").value("Liverpool Galerías Toluca"))
        .andExpect(matchesContract());
  }

  @Test
  void anInvalidEstimatedDeliveryDateComesAsNull() throws Exception {
    Order order = withDetail();
    orders.replaceAll(
        List.of(
            new Order(
                order.number(),
                order.customerId(),
                order.salesChannel(),
                Optional.empty(),
                order.store(),
                order.items())));

    getOrder("3010091676")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orderStatus").value(nullValue()))
        .andExpect(matchesContract());
  }

  @Test
  void answers404ForUnknownOrder() throws Exception {
    getOrder("3010091677")
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("No encontrado"))
        .andExpect(jsonPath("$.detail").value("No existe un pedido con ese número."))
        .andExpect(jsonPath("$.instance").value(ORDERS + "3010091677"))
        .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"))
        .andExpect(matchesContract());
  }

  @Test
  void rejectsMalformedOrderRef() throws Exception {
    getOrder("no.valido")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.invalidFields[0].field").value("orderRef"))
        .andExpect(responseMatchesContract());
  }

  private ResultActions getOrder(String orderRef) throws Exception {
    return mockMvc.perform(
        get(ORDERS + orderRef)
            .header(ApiKeyAuthenticationFilter.HEADER_NAME, OrderWebTestConfiguration.API_KEY));
  }
}
