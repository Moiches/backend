package mx.com.liverpool.customerorders.order.adapter.in.web;

import static mx.com.liverpool.customerorders.order.OrderFixtures.WITH_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.singleItem;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withDetail;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withoutDetail;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.matchesContract;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.responseMatchesContract;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import mx.com.liverpool.customerorders.order.application.FakeOrderSystem;
import mx.com.liverpool.customerorders.order.application.FakeSyncLock;
import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ApiKeyAuthenticationFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** La sincronización a demanda por HTTP, con sus dos rechazos, revisada contra el contrato. */
@OrderWebMvcTest
class SyncControllerTest {

  private static final String SYNC = "/api/v1/sync";

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private FakeOrderSystem orderSystem;

  @Autowired
  private FakeSyncLock syncLock;

  @Autowired
  private InMemoryOrderRepository orders;

  @BeforeEach
  void startWithAnEmptyCopyAndTheLockFree() {
    orders.clear();
    orderSystem.willReturn(List.of());
    syncLock.heldByAnother(false);
  }

  @Test
  void copiesTheOrdersAndAnswersWhatChanged() throws Exception {
    orderSystem.willReturn(
        new DownloadedOrders(List.of(withDetail(), withoutDetail(), singleItem()), 4, 1));

    synchronize()
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.startedAt").value(OrderWebTestConfiguration.NOW.toString()))
        .andExpect(jsonPath("$.finishedAt").value(OrderWebTestConfiguration.NOW.toString()))
        .andExpect(jsonPath("$.ordersReceived").value(4))
        .andExpect(jsonPath("$.inserted").value(3))
        .andExpect(jsonPath("$.updated").value(0))
        .andExpect(jsonPath("$.deleted").value(0))
        .andExpect(jsonPath("$.skipped").value(1))
        .andExpect(jsonPath("$.itemsWithoutDetail").value(3))
        .andExpect(matchesContract());
    assertThat(orders.findByNumber(WITH_DETAIL)).contains(withDetail());
  }

  @Test
  void answers409WhileAnotherSynchronizationIsRunning() throws Exception {
    syncLock.heldByAnother(true);
    int downloads = orderSystem.downloads();

    synchronize()
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Conflicto"))
        .andExpect(
            jsonPath("$.detail")
                .value("Ya hay una sincronización en curso; intenta en unos minutos."))
        .andExpect(jsonPath("$.instance").value(SYNC))
        .andExpect(jsonPath("$.code").value("SYNC_IN_PROGRESS"))
        .andExpect(matchesContract());
    assertThat(orderSystem.downloads()).isEqualTo(downloads);
  }

  @Test
  void answers502AndKeepsTheLastGoodCopyWhenTheOrderSystemFails() throws Exception {
    orderSystem.willReturn(List.of(withDetail()));
    synchronize().andExpect(status().isOk());
    orderSystem.willFail("mockapi no respondió en /pedidos.");

    synchronize()
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Falla en un sistema externo"))
        .andExpect(
            jsonPath("$.detail")
                .value("El sistema de pedidos no respondió; se conserva la última copia buena."))
        .andExpect(jsonPath("$.code").value("ORDER_SYSTEM_UNAVAILABLE"))
        .andExpect(matchesContract());
    assertThat(orders.findByNumber(WITH_DETAIL)).contains(withDetail());
  }

  @Test
  void requiresTheApiKey() throws Exception {
    int downloads = orderSystem.downloads();

    mockMvc
        .perform(post(SYNC))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("API_KEY_MISSING"))
        .andExpect(responseMatchesContract());
    assertThat(orderSystem.downloads()).isEqualTo(downloads);
  }

  private ResultActions synchronize() throws Exception {
    return mockMvc.perform(
        post(SYNC)
            .header(ApiKeyAuthenticationFilter.HEADER_NAME, OrderWebTestConfiguration.API_KEY));
  }
}
