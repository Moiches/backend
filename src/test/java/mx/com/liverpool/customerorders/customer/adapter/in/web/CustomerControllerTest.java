package mx.com.liverpool.customerorders.customer.adapter.in.web;

import static mx.com.liverpool.customerorders.customer.CustomerFixtures.JORGE;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.MARIA;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.matchesContract;
import static mx.com.liverpool.customerorders.shared.adapter.in.web.OpenApiContract.responseMatchesContract;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import mx.com.liverpool.customerorders.customer.application.CustomerService;
import mx.com.liverpool.customerorders.customer.application.InMemoryCustomerRepository;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ApiKeyAuthenticationFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.lang.Nullable;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Clientes por HTTP: rutas, encabezados y errores, revisados contra el contrato. */
@CustomerWebMvcTest
class CustomerControllerTest {

  private static final String CUSTOMERS = "/api/v1/customers";
  private static final String MARIA_PATH = CUSTOMERS + "/" + MARIA.value();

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

  private static final String JORGE_JSON =
      """
      {
        "userId": "12665a1b2c3d4e5f6a7b8c9d0e",
        "firstName": "Jorge",
        "paternalLastName": "Ramírez",
        "email": "jorge.ramirez@example.com"
      }
      """;

  private static final String CHANGES_JSON =
      """
      {
        "firstName": "María José",
        "paternalLastName": "Hernández",
        "maternalLastName": null,
        "email": "mj.hernandez@example.com"
      }
      """;

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private InMemoryCustomerRepository repository;

  @BeforeEach
  void startWithoutCustomers() {
    repository.clear();
  }

  @Nested
  class Creation {

    @Test
    void answersTheCustomerWithItsLocationAndVersion() throws Exception {
      create(MARIA_JSON)
          .andExpect(status().isCreated())
          .andExpect(header().string(HttpHeaders.LOCATION, MARIA_PATH))
          .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
          .andExpect(jsonPath("$.userId").value(MARIA.value()))
          .andExpect(jsonPath("$.firstName").value("María"))
          .andExpect(jsonPath("$.maternalLastName").value("López"))
          .andExpect(jsonPath("$.email").value("maria.hernandez@example.com"))
          .andExpect(jsonPath("$.addresses").isEmpty())
          .andExpect(jsonPath("$.orders").isEmpty())
          .andExpect(matchesContract());
    }

    @Test
    void maternalLastNameIsOptional() throws Exception {
      create(JORGE_JSON)
          .andExpect(status().isCreated())
          .andExpect(jsonPath("$.maternalLastName").value(nullValue()))
          .andExpect(matchesContract());
    }

    @Test
    void reportsEveryInvalidField() throws Exception {
      String invalid =
          """
          {
            "userId": "maría lópez",
            "firstName": " ",
            "paternalLastName": "Hernández",
            "email": "no-es-un-correo"
          }
          """;

      create(invalid)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
          .andExpect(
              jsonPath("$.invalidFields[*].field")
                  .value(containsInAnyOrder("userId", "firstName", "email")))
          .andExpect(responseMatchesContract());
    }

    @Test
    void rejectsRepeatedUserId() throws Exception {
      create(MARIA_JSON);

      create(MARIA_JSON)
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.code").value("CUSTOMER_ALREADY_EXISTS"))
          .andExpect(jsonPath("$.detail").value("Ya existe un cliente con ese userId."))
          .andExpect(matchesContract());
    }

    @Test
    void rejectsTheEmailOfAnotherCustomerIgnoringCase() throws Exception {
      create(MARIA_JSON);

      create(JORGE_JSON.replace("jorge.ramirez@example.com", "MARIA.Hernandez@example.com"))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"))
          .andExpect(matchesContract());
    }
  }

  @Nested
  class Query {

    @Test
    void answersTheCustomerWithItsVersion() throws Exception {
      create(MARIA_JSON);

      mockMvc
          .perform(withApiKey(get(MARIA_PATH)))
          .andExpect(status().isOk())
          .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
          .andExpect(jsonPath("$.userId").value(MARIA.value()))
          .andExpect(matchesContract());
    }

    @Test
    void answers404ForUnknownCustomer() throws Exception {
      mockMvc
          .perform(withApiKey(get(MARIA_PATH)))
          .andExpect(status().isNotFound())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
          .andExpect(jsonPath("$.title").value("No encontrado"))
          .andExpect(jsonPath("$.detail").value("No existe un cliente con ese userId."))
          .andExpect(jsonPath("$.instance").value(MARIA_PATH))
          .andExpect(jsonPath("$.code").value("CUSTOMER_NOT_FOUND"))
          .andExpect(matchesContract());
    }

    @Test
    void rejectsMalformedUserId() throws Exception {
      mockMvc
          .perform(withApiKey(get(CUSTOMERS + "/no.valido")))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.invalidFields[0].field").value("userId"))
          .andExpect(responseMatchesContract());
    }
  }

  @Nested
  class Listing {

    @Test
    void listsCustomersByUserIdInPages() throws Exception {
      create(MARIA_JSON);
      create(JORGE_JSON);

      mockMvc
          .perform(withApiKey(get(CUSTOMERS).param("page", "0").param("size", "1")))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.content.length()").value(1))
          .andExpect(jsonPath("$.content[0].userId").value(JORGE.value()))
          .andExpect(jsonPath("$.page").value(0))
          .andExpect(jsonPath("$.size").value(1))
          .andExpect(jsonPath("$.totalElements").value(2))
          .andExpect(jsonPath("$.totalPages").value(2))
          .andExpect(matchesContract());
    }

    @Test
    void answersTheFirstPageOf20ByDefault() throws Exception {
      mockMvc
          .perform(withApiKey(get(CUSTOMERS)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.content").isEmpty())
          .andExpect(jsonPath("$.page").value(0))
          .andExpect(jsonPath("$.size").value(20))
          .andExpect(jsonPath("$.totalPages").value(0))
          .andExpect(matchesContract());
    }

    @Test
    void rejectsPagesOfMoreThan100() throws Exception {
      mockMvc
          .perform(withApiKey(get(CUSTOMERS).param("size", "101")))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.invalidFields[0].field").value("size"))
          .andExpect(responseMatchesContract());
    }
  }

  @Nested
  class Update {

    @Test
    void replacesTheDataAndAnswersTheNewVersion() throws Exception {
      create(MARIA_JSON);

      update(CHANGES_JSON, "\"0\"")
          .andExpect(status().isOk())
          .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
          .andExpect(jsonPath("$.firstName").value("María José"))
          .andExpect(jsonPath("$.maternalLastName").value(nullValue()))
          .andExpect(jsonPath("$.email").value("mj.hernandez@example.com"))
          .andExpect(matchesContract());
    }

    @Test
    void withoutIfMatchAppliesOverAnyVersion() throws Exception {
      create(MARIA_JSON);
      update(CHANGES_JSON, null);

      update(CHANGES_JSON, null)
          .andExpect(status().isOk())
          .andExpect(header().string(HttpHeaders.ETAG, "\"2\""))
          .andExpect(matchesContract());
    }

    @Test
    void answers412WhenTheCustomerChangedSinceItWasRead() throws Exception {
      create(MARIA_JSON);
      update(CHANGES_JSON, "\"0\"");

      update(CHANGES_JSON, "\"0\"")
          .andExpect(status().isPreconditionFailed())
          .andExpect(jsonPath("$.code").value("PRECONDITION_FAILED"))
          .andExpect(matchesContract());
    }

    @Test
    void reportsInvalidBodyFieldsByName() throws Exception {
      create(MARIA_JSON);

      update(CHANGES_JSON.replace("mj.hernandez@example.com", "sin-arroba"), null)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.invalidFields[0].field").value("email"))
          .andExpect(responseMatchesContract());
    }

    @Test
    void rejectsTheEmailOfAnotherCustomer() throws Exception {
      create(MARIA_JSON);
      create(JORGE_JSON);

      update(CHANGES_JSON.replace("mj.hernandez@example.com", "jorge.ramirez@example.com"), null)
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"))
          .andExpect(matchesContract());
    }

    @Test
    void answers404ForUnknownCustomer() throws Exception {
      update(CHANGES_JSON, null)
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("CUSTOMER_NOT_FOUND"))
          .andExpect(matchesContract());
    }

    @Test
    void answers503WhenOtherChangesWinEveryAttempt() throws Exception {
      create(MARIA_JSON);
      repository.simulateConcurrentChanges(CustomerService.MAX_ATTEMPTS);

      update(CHANGES_JSON, null)
          .andExpect(status().isServiceUnavailable())
          .andExpect(header().string(HttpHeaders.RETRY_AFTER, "1"))
          .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
          .andExpect(matchesContract());
    }
  }

  @Nested
  class Deletion {

    @Test
    void deletesTheCustomerForever() throws Exception {
      create(MARIA_JSON);

      mockMvc
          .perform(withApiKey(delete(MARIA_PATH)))
          .andExpect(status().isNoContent())
          .andExpect(matchesContract());
      mockMvc.perform(withApiKey(get(MARIA_PATH))).andExpect(status().isNotFound());
    }

    @Test
    void answers404ForUnknownCustomer() throws Exception {
      mockMvc
          .perform(withApiKey(delete(MARIA_PATH)))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("CUSTOMER_NOT_FOUND"))
          .andExpect(matchesContract());
    }
  }

  private ResultActions create(String json) throws Exception {
    return mockMvc.perform(
        withApiKey(post(CUSTOMERS)).contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions update(String json, @Nullable String ifMatch) throws Exception {
    MockHttpServletRequestBuilder request =
        withApiKey(put(MARIA_PATH)).contentType(MediaType.APPLICATION_JSON).content(json);
    if (ifMatch != null) {
      request.header(HttpHeaders.IF_MATCH, ifMatch);
    }
    return mockMvc.perform(request);
  }

  private static MockHttpServletRequestBuilder withApiKey(MockHttpServletRequestBuilder request) {
    return request.header(
        ApiKeyAuthenticationFilter.HEADER_NAME, CustomerWebTestConfiguration.API_KEY);
  }
}
