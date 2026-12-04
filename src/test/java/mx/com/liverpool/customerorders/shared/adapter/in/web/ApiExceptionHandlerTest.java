package mx.com.liverpool.customerorders.shared.adapter.in.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ApiKeyAuthenticationFilter;
import mx.com.liverpool.customerorders.shared.config.SecurityConfig;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Forma de las respuestas de error del API, con un controlador de prueba que falla a propósito. */
@WebMvcTest(controllers = ApiExceptionHandlerTest.SampleController.class)
@Import({SecurityConfig.class, ApiExceptionHandlerTest.SampleController.class})
@TestPropertySource(properties = "app.security.api-key=" + ApiExceptionHandlerTest.API_KEY)
class ApiExceptionHandlerTest {

  static final String API_KEY = "clave-de-prueba-123456";

  @Autowired
  private MockMvc mockMvc;

  @Test
  void reportsEachInvalidBodyField() throws Exception {
    mockMvc
        .perform(
            withApiKey(post("/api/v1/samples"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \" \"}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Solicitud inválida"))
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.invalidFields[0].field").value("name"))
        .andExpect(jsonPath("$.invalidFields[0].message").isNotEmpty());
  }

  @Test
  void reportsBodyFieldsByNameWhenOtherParametersAreValidatedToo() throws Exception {
    mockMvc
        .perform(
            withApiKey(put("/api/v1/samples/abc"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \" \"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.invalidFields.length()").value(1))
        .andExpect(jsonPath("$.invalidFields[0].field").value("name"));
  }

  @Test
  void reportsValueThatBreaksDomainRule() throws Exception {
    mockMvc
        .perform(withApiKey(get("/api/v1/samples/regla")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.invalidFields[0].field").value("postalCode"))
        .andExpect(jsonPath("$.invalidFields[0].message").value("Debe tener 5 dígitos."));
  }

  @Test
  void reportsMalformedJson() throws Exception {
    mockMvc
        .perform(
            withApiKey(post("/api/v1/samples"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
  }

  @Test
  void reportsMissingQueryParameter() throws Exception {
    mockMvc
        .perform(withApiKey(get("/api/v1/samples")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.invalidFields[0].field").value("size"));
  }

  @Test
  void reportsQueryParameterWithWrongType() throws Exception {
    mockMvc
        .perform(withApiKey(get("/api/v1/samples").param("size", "diez")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.invalidFields[0].field").value("size"));
  }

  @Test
  void reportsQueryParameterOutOfRange() throws Exception {
    mockMvc
        .perform(withApiKey(get("/api/v1/samples").param("size", "500")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.invalidFields[0].field").value("size"));
  }

  @Test
  void reportsUnknownRoute() throws Exception {
    mockMvc
        .perform(withApiKey(get("/api/v1/no-existe")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
        .andExpect(jsonPath("$.detail").value("No existe el recurso solicitado."));
  }

  @Test
  void reportsUnsupportedMethod() throws Exception {
    mockMvc
        .perform(withApiKey(delete("/api/v1/samples")))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
  }

  @Test
  void hidesTheCauseOfUnexpectedErrors() throws Exception {
    mockMvc
        .perform(withApiKey(get("/api/v1/samples/falla")))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(jsonPath("$.detail").value("Ocurrió un error inesperado."))
        .andExpect(content().string(not(containsString("secreto interno"))));
  }

  private static MockHttpServletRequestBuilder withApiKey(MockHttpServletRequestBuilder request) {
    return request.header(ApiKeyAuthenticationFilter.HEADER_NAME, API_KEY);
  }

  @RestController
  @RequestMapping("/api/v1/samples")
  static class SampleController {

    @PostMapping
    String create(@Valid @RequestBody SampleRequest request) {
      return request.name();
    }

    @GetMapping
    String list(@RequestParam @Max(100) int size) {
      return "ok";
    }

    @GetMapping("/falla")
    String fail() {
      throw new IllegalStateException("secreto interno");
    }

    @GetMapping("/regla")
    String breakDomainRule() {
      throw new InvalidValueException("postalCode", "Debe tener 5 dígitos.");
    }

    @PutMapping("/{id}")
    String replace(
        @PathVariable @Pattern(regexp = "[a-z]+") String id,
        @Valid @RequestBody SampleRequest request) {
      return id + request.name();
    }
  }

  record SampleRequest(@NotBlank String name) {}
}
