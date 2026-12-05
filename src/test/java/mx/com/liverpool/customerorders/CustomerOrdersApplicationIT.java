package mx.com.liverpool.customerorders;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Revisa el esqueleto de punta a punta con la aplicación completa: salud, seguridad, métricas y
 * la publicación del contrato.
 *
 * <p>Las métricas de la sincronización y de la búsqueda existen desde el arranque, en cero, para
 * que las alertas y los tableros no dependan de que ya haya corrido una.
 */
@RunningApplication
class CustomerOrdersApplicationIT {

  @Autowired
  private TestRestTemplate rest;

  @Test
  void healthIsOpenAndHidesDetailsWithoutApiKey() {
    ResponseEntity<String> response = rest.getForEntity("/actuator/health", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).contains("\"status\":\"UP\"").doesNotContain("mongo");
  }

  @Test
  void healthShowsMongoDbAndTheOrderSyncWithApiKey() {
    ResponseEntity<String> response = getWithApiKey("/actuator/health");

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody())
        .contains("\"mongo\":{\"status\":\"UP\"")
        .contains("\"orderSync\":{\"status\":\"UP\"");
  }

  @Test
  void readinessDoesNotDependOnTheOrderSystem() {
    ResponseEntity<String> response = getWithApiKey("/actuator/health/readiness");

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).contains("\"mongo\"").doesNotContain("orderSync");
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

  @Test
  void publishesTheSynchronizationMetricsFromTheStart() {
    ResponseEntity<String> response = getWithApiKey("/actuator/prometheus");

    assertThat(response.getBody())
        .contains("orders_sync_seconds_count")
        .contains("orders_sync_changes_total")
        .contains("orders_sync_dirty_data_total");
  }

  @Test
  void publishesTheSearchMetricsFromTheStart() {
    ResponseEntity<String> response = getWithApiKey("/actuator/prometheus");

    // Incluso la de las búsquedas fallidas, aunque ninguna haya fallado.
    assertThat(response.getBody())
        .containsPattern("search_queries_seconds_count\\{[^}]*outcome=\"failure\"");
  }

  @Test
  void publishesTheContractWithoutApiKey() {
    ResponseEntity<String> response = rest.getForEntity("/openapi.yaml", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).startsWith("openapi: 3.0.3");
  }

  @Test
  void swaggerUiShowsTheHandWrittenContract() {
    ResponseEntity<String> page = rest.getForEntity("/swagger-ui.html", String.class);
    ResponseEntity<String> config = rest.getForEntity("/v3/api-docs/swagger-config", String.class);

    assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(page.getBody()).contains("<title>Swagger UI</title>");
    assertThat(config.getBody()).contains("\"url\":\"/openapi.yaml\"");
  }

  @Test
  void doesNotPublishContractDeducedFromCode() {
    ResponseEntity<String> response = rest.getForEntity("/v3/api-docs", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  private ResponseEntity<String> getWithApiKey(String path) {
    HttpHeaders headers = new HttpHeaders();
    headers.set("X-API-Key", RunningApplication.API_KEY);
    return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }
}
