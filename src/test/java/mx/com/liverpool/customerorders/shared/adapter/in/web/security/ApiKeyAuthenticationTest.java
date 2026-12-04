package mx.com.liverpool.customerorders.shared.adapter.in.web.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import mx.com.liverpool.customerorders.shared.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/** Autenticación con API key y protección CSRF sobre la cadena de seguridad real del servicio. */
@WebMvcTest(controllers = ApiKeyAuthenticationTest.PingController.class)
@Import({SecurityConfig.class, ApiKeyAuthenticationTest.PingController.class})
@TestPropertySource(properties = "app.security.api-key=" + ApiKeyAuthenticationTest.API_KEY)
class ApiKeyAuthenticationTest {

  static final String API_KEY = "clave-de-prueba-123456";

  private static final String HEADER = ApiKeyAuthenticationFilter.HEADER_NAME;
  private static final String WRONG_KEY = "otra-clave-cualquiera";

  @Autowired
  private MockMvc mockMvc;

  @Test
  void rejectsApiRequestWithoutKey() throws Exception {
    mockMvc
        .perform(get("/api/v1/ping"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "ApiKey header=\"X-API-Key\""))
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.title").value("No autenticado"))
        .andExpect(jsonPath("$.code").value("API_KEY_MISSING"))
        .andExpect(jsonPath("$.instance").value("/api/v1/ping"));
  }

  @Test
  void rejectsApiRequestWithWrongKey() throws Exception {
    mockMvc
        .perform(get("/api/v1/ping").header(HEADER, WRONG_KEY))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("API_KEY_INVALID"));
  }

  @Test
  void acceptsApiRequestWithValidKey() throws Exception {
    mockMvc
        .perform(get("/api/v1/ping").header(HEADER, API_KEY))
        .andExpect(status().isOk())
        .andExpect(content().string("pong"));
  }

  @Test
  void leavesPathsOutsideTheApiOpen() throws Exception {
    mockMvc.perform(get("/ping")).andExpect(status().isOk());
  }

  @Test
  void rejectsWrongKeyEvenOnOpenPaths() throws Exception {
    mockMvc
        .perform(get("/ping").header(HEADER, WRONG_KEY))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("API_KEY_INVALID"));
  }

  @Test
  void acceptsApiWritesWithoutCsrfToken() throws Exception {
    mockMvc
        .perform(post("/api/v1/ping").header(HEADER, API_KEY))
        .andExpect(status().isOk())
        .andExpect(content().string("pong"));
  }

  @Test
  void requiresCsrfTokenForWritesOutsideTheApi() throws Exception {
    mockMvc
        .perform(post("/ping"))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
        // El rechazo no debe abrir una sesión: el servicio no guarda estado.
        .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
  }

  @RestController
  static class PingController {

    @RequestMapping(
        path = {"/api/v1/ping", "/ping"},
        method = {RequestMethod.GET, RequestMethod.POST})
    String ping() {
      return "pong";
    }
  }
}
