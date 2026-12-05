package mx.com.liverpool.customerorders.customer.adapter.in.web;

import static mx.com.liverpool.customerorders.customer.CustomerFixtures.JORGE;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.MARIA;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.jorge;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.maria;
import static mx.com.liverpool.customerorders.order.OrderFixtures.physicalStore;
import static mx.com.liverpool.customerorders.order.OrderFixtures.singleItem;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withDetail;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withoutDetail;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.matchesContract;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.responseMatchesContract;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import mx.com.liverpool.customerorders.customer.application.InMemoryCustomerRepository;
import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ApiKeyAuthenticationFilter;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Los pedidos de un cliente por HTTP, revisados contra el contrato. */
@CustomerWebMvcTest
class CustomerOrdersControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private InMemoryCustomerRepository customers;

  @Autowired
  private InMemoryOrderRepository orders;

  @BeforeEach
  void startWithTwoCustomersAndTheOrdersOfTheOrderSystem() {
    customers.clear();
    customers.add(maria());
    customers.add(jorge());
    orders.clear();
    orders.replaceAll(List.of(withDetail(), withoutDetail(), singleItem(), physicalStore()));
  }

  @Test
  void listsTheOrdersOfTheCustomerSortedAsTextWithTheirItems() throws Exception {
    mockMvc
        .perform(ordersOf(MARIA))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.content[*].orderRef")
                .value(contains("3010091676", "30100916760987", "632005897")))
        .andExpect(jsonPath("$.content[0].items[0].quantity").value(3))
        .andExpect(jsonPath("$.content[0].items[0].detailAvailable").value(true))
        .andExpect(jsonPath("$.content[1].items[*].detailAvailable").value(everyItem(is(false))))
        .andExpect(jsonPath("$.content[2].items[*].detailAvailable").value(everyItem(is(false))))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(20))
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(1))
        .andExpect(matchesContract());
  }

  @Test
  void listsTheOrdersInPages() throws Exception {
    mockMvc
        .perform(ordersOf(MARIA).param("page", "1").param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[*].orderRef").value(contains("632005897")))
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(matchesContract());
  }

  @Test
  void customersWithoutOrdersGetAnEmptyPage() throws Exception {
    mockMvc
        .perform(ordersOf(JORGE))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isEmpty())
        .andExpect(jsonPath("$.totalElements").value(0))
        .andExpect(matchesContract());
  }

  @Test
  void answers404ForUnknownCustomer() throws Exception {
    customers.clear();

    mockMvc
        .perform(ordersOf(MARIA))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("CUSTOMER_NOT_FOUND"))
        .andExpect(matchesContract());
  }

  @Test
  void rejectsPagesOfMoreThan100() throws Exception {
    mockMvc
        .perform(ordersOf(MARIA).param("size", "101"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.invalidFields[0].field").value("size"))
        .andExpect(responseMatchesContract());
  }

  private static MockHttpServletRequestBuilder ordersOf(CustomerId customerId) {
    return get("/api/v1/customers/{userId}/orders", customerId.value())
        .header(ApiKeyAuthenticationFilter.HEADER_NAME, CustomerWebTestConfiguration.API_KEY);
  }
}
