package mx.com.liverpool.customerorders.customer.adapter.in.web;

import static mx.com.liverpool.customerorders.customer.CustomerFixtures.MARIA;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.durazno;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.juarez;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.mariaData;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.matchesContract;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.responseMatchesContract;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import java.util.stream.IntStream;
import mx.com.liverpool.customerorders.customer.application.CustomerService;
import mx.com.liverpool.customerorders.customer.application.InMemoryCustomerRepository;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ApiKeyAuthenticationFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Direcciones de envío por HTTP: rutas, encabezados y errores, revisados contra el contrato. */
@CustomerWebMvcTest
class ShippingAddressControllerTest {

  private static final String ADDRESSES = "/api/v1/customers/" + MARIA.value() + "/addresses";

  private static final String DURAZNO_JSON =
      """
      {
        "street": "Calle Durazno",
        "exteriorNumber": "27",
        "interiorNumber": "3",
        "neighborhood": "Las Águilas",
        "postalCode": "01710",
        "municipality": "Álvaro Obregón",
        "city": "Ciudad de México",
        "state": "Ciudad de México",
        "references": "Portón negro junto a la papelería",
        "isDefault": false
      }
      """;

  private static final String JUAREZ_JSON =
      """
      {
        "street": "Avenida Juárez",
        "exteriorNumber": "2925",
        "neighborhood": "La Paz",
        "postalCode": "72160",
        "municipality": "Puebla",
        "city": "Puebla",
        "state": "Puebla"
      }
      """;

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private InMemoryCustomerRepository repository;

  @Autowired
  private CustomerService customers;

  @BeforeEach
  void startWithMariaWithoutAddresses() {
    repository.clear();
    customers.register(MARIA, mariaData());
  }

  @Nested
  class Addition {

    @Test
    void theFirstAddressBecomesTheDefaultOne() throws Exception {
      MvcResult result =
          add(DURAZNO_JSON)
              .andExpect(status().isCreated())
              .andExpect(jsonPath("$.street").value("Calle Durazno"))
              .andExpect(jsonPath("$.interiorNumber").value("3"))
              .andExpect(jsonPath("$.isDefault").value(true))
              .andExpect(matchesContract())
              .andReturn();

      String addressId = JsonPath.read(result.getResponse().getContentAsString(), "$.addressId");
      assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
          .isEqualTo(ADDRESSES + "/" + addressId);
    }

    @Test
    void optionalFieldsComeBackAsNull() throws Exception {
      add(JUAREZ_JSON)
          .andExpect(status().isCreated())
          .andExpect(jsonPath("$.interiorNumber").value(nullValue()))
          .andExpect(jsonPath("$.references").value(nullValue()))
          .andExpect(matchesContract());
    }

    @Test
    void reportsInvalidFieldsByName() throws Exception {
      add(DURAZNO_JSON.replace("\"01710\"", "\"1710\""))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.invalidFields[0].field").value("postalCode"))
          .andExpect(responseMatchesContract());
    }

    @Test
    void answers404ForUnknownCustomer() throws Exception {
      mockMvc
          .perform(
              withApiKey(post("/api/v1/customers/desconocido/addresses"))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(DURAZNO_JSON))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("CUSTOMER_NOT_FOUND"))
          .andExpect(matchesContract());
    }

    @Test
    void answers409AfterTenAddresses() throws Exception {
      IntStream.range(0, Customer.MAX_SHIPPING_ADDRESSES)
          .forEach(i -> customers.addShippingAddress(MARIA, juarez(false)));

      add(DURAZNO_JSON)
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.code").value("ADDRESS_LIMIT_REACHED"))
          .andExpect(matchesContract());
    }

    @Test
    void answers503WhenOtherChangesWinEveryAttempt() throws Exception {
      repository.simulateConcurrentChanges(CustomerService.MAX_ATTEMPTS);

      add(DURAZNO_JSON)
          .andExpect(status().isServiceUnavailable())
          .andExpect(header().string(HttpHeaders.RETRY_AFTER, "1"))
          .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
          .andExpect(matchesContract());
    }
  }

  @Nested
  class Queries {

    @Test
    void listsTheAddressesInTheOrderTheyWereAdded() throws Exception {
      customers.addShippingAddress(MARIA, durazno(false));
      customers.addShippingAddress(MARIA, juarez(true));

      mockMvc
          .perform(withApiKey(get(ADDRESSES)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(2))
          .andExpect(jsonPath("$[0].street").value("Calle Durazno"))
          .andExpect(jsonPath("$[0].isDefault").value(false))
          .andExpect(jsonPath("$[1].street").value("Avenida Juárez"))
          .andExpect(jsonPath("$[1].isDefault").value(true))
          .andExpect(matchesContract());
    }

    @Test
    void listIsEmptyWithoutAddresses() throws Exception {
      mockMvc
          .perform(withApiKey(get(ADDRESSES)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$").isEmpty())
          .andExpect(matchesContract());
    }

    @Test
    void listAnswers404ForUnknownCustomer() throws Exception {
      mockMvc
          .perform(withApiKey(get("/api/v1/customers/desconocido/addresses")))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("CUSTOMER_NOT_FOUND"))
          .andExpect(matchesContract());
    }

    @Test
    void answersOneAddress() throws Exception {
      ShippingAddress added = customers.addShippingAddress(MARIA, durazno(false));

      mockMvc
          .perform(withApiKey(get(ADDRESSES + "/" + added.addressId())))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.addressId").value(added.addressId().toString()))
          .andExpect(jsonPath("$.postalCode").value("01710"))
          .andExpect(matchesContract());
    }

    @Test
    void answers404ForUnknownAddress() throws Exception {
      mockMvc
          .perform(withApiKey(get(ADDRESSES + "/" + UUID.randomUUID())))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"))
          .andExpect(
              jsonPath("$.detail")
                  .value("El cliente no tiene una dirección de envío con ese addressId."))
          .andExpect(matchesContract());
    }

    @Test
    void rejectsMalformedAddressId() throws Exception {
      mockMvc
          .perform(withApiKey(get(ADDRESSES + "/no-es-uuid")))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.invalidFields[0].field").value("addressId"))
          .andExpect(responseMatchesContract());
    }
  }

  @Nested
  class Update {

    @Test
    void replacesTheDataAndCanMoveTheDefaultMark() throws Exception {
      ShippingAddress first = customers.addShippingAddress(MARIA, durazno(false));
      ShippingAddress second = customers.addShippingAddress(MARIA, durazno(false));
      String juarezAsDefault = JUAREZ_JSON.replace("}", ", \"isDefault\": true}");

      mockMvc
          .perform(
              withApiKey(put(ADDRESSES + "/" + second.addressId()))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(juarezAsDefault))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.addressId").value(second.addressId().toString()))
          .andExpect(jsonPath("$.street").value("Avenida Juárez"))
          .andExpect(jsonPath("$.isDefault").value(true))
          .andExpect(matchesContract());
      assertThat(customers.getShippingAddress(MARIA, first.addressId()).isDefault()).isFalse();
    }

    @Test
    void answers404ForUnknownAddress() throws Exception {
      mockMvc
          .perform(
              withApiKey(put(ADDRESSES + "/" + UUID.randomUUID()))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(JUAREZ_JSON))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"))
          .andExpect(matchesContract());
    }
  }

  @Nested
  class Deletion {

    @Test
    void deletingTheDefaultPromotesTheOldestRemaining() throws Exception {
      ShippingAddress first = customers.addShippingAddress(MARIA, durazno(false));
      ShippingAddress second = customers.addShippingAddress(MARIA, juarez(false));

      mockMvc
          .perform(withApiKey(delete(ADDRESSES + "/" + first.addressId())))
          .andExpect(status().isNoContent())
          .andExpect(matchesContract());

      assertThat(customers.listShippingAddresses(MARIA))
          .singleElement()
          .satisfies(
              address -> {
                assertThat(address.addressId()).isEqualTo(second.addressId());
                assertThat(address.isDefault()).isTrue();
              });
    }

    @Test
    void answers404ForUnknownAddress() throws Exception {
      mockMvc
          .perform(withApiKey(delete(ADDRESSES + "/" + UUID.randomUUID())))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"))
          .andExpect(matchesContract());
    }
  }

  private ResultActions add(String json) throws Exception {
    return mockMvc.perform(
        withApiKey(post(ADDRESSES)).contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private static MockHttpServletRequestBuilder withApiKey(MockHttpServletRequestBuilder request) {
    return request.header(
        ApiKeyAuthenticationFilter.HEADER_NAME, CustomerWebTestConfiguration.API_KEY);
  }
}
