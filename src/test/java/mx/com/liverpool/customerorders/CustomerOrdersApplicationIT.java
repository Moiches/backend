package mx.com.liverpool.customerorders;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Arranca la aplicación completa contra MongoDB Atlas Local y revisa el esqueleto de punta a
 * punta: salud, seguridad y métricas.
 *
 * <p>Spring Boot apaga las métricas y las trazas en las pruebas.
 * {@link AutoConfigureObservability} las vuelve a encender para que la aplicación arranque con la
 * misma configuración que en producción.
 */
@SpringBootTest(
    webEnvironment = WebEnvironment.RANDOM_PORT,
    properties = "app.security.api-key=" + CustomerOrdersApplicationIT.API_KEY)
@AutoConfigureObservability
@Import(TestcontainersConfiguration.class)
class CustomerOrdersApplicationIT {

  static final String API_KEY = "clave-de-integracion-123456";

  @Autowired
  private TestRestTemplate rest;

  @Test
  void healthIsOpenAndHidesDetailsWithoutApiKey() {
    ResponseEntity<String> response = rest.getForEntity("/actuator/health", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).contains("\"status\":\"UP\"").doesNotContain("mongo");
  }

  @Test
  void healthShowsMongoDbWithApiKey() {
    ResponseEntity<String> response = getWithApiKey("/actuator/health");

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).contains("\"mongo\":{\"status\":\"UP\"");
  }

  @Test
  void apiRequiresApiKey() {
    ResponseEntity<String> response = rest.getForEntity("/api/v1/customers", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(response.getHeaders().getContentType())
        .isNotNull()
        .matches(type -> type.isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    assertThat(response.getBody()).contains("\"code\":\"API_KEY_MISSING\"");
  }

  @Test
  void prometheusMetricsRequireApiKey() {
    ResponseEntity<String> anonymous = rest.getForEntity("/actuator/prometheus", String.class);
    ResponseEntity<String> authenticated = getWithApiKey("/actuator/prometheus");

    assertThat(anonymous.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(authenticated.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(authenticated.getBody()).contains("jvm_memory_used_bytes");
  }

  private ResponseEntity<String> getWithApiKey(String path) {
    HttpHeaders headers = new HttpHeaders();
    headers.set("X-API-Key", API_KEY);
    return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }
}
