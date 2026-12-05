package mx.com.liverpool.customerorders.order.config;

import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.MockApiOrderSystem.RESILIENCE_INSTANCE;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import mx.com.liverpool.customerorders.RunningApplication;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystemException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Los reintentos y el circuit breaker de mockapi tal como quedan con {@code application.yaml}: las
 * pruebas con WireMock usan su propia copia, así que aquí se revisa la configuración real.
 */
@RunningApplication
class OrderSystemResilienceIT {

  @Autowired
  private RetryRegistry retryRegistry;

  @Autowired
  private CircuitBreakerRegistry circuitBreakerRegistry;

  @Test
  void retriesOnlyPassingFailuresThreeTimesWithGrowingWaits() {
    RetryConfig retry = retryRegistry.retry(RESILIENCE_INSTANCE).getRetryConfig();

    assertThat(retry.getMaxAttempts()).isEqualTo(4);
    assertThat(retry.getIntervalBiFunction().apply(1, null)).isEqualTo(500L);
    assertThat(retry.getIntervalBiFunction().apply(3, null)).isEqualTo(2_000L);
    assertThat(retry.getExceptionPredicate())
        .accepts(
            new ResourceAccessException("mockapi no respondió"),
            respondedWith(HttpStatus.SERVICE_UNAVAILABLE),
            respondedWith(HttpStatus.TOO_MANY_REQUESTS))
        .rejects(
            respondedWith(HttpStatus.NOT_FOUND),
            new OrderSystemException("mockapi respondió /pedidos sin una lista de registros."));
  }

  @Test
  void stopsCallingWhenHalfOfTheLastTenCallsFailed() {
    CircuitBreakerConfig circuitBreaker =
        circuitBreakerRegistry.circuitBreaker(RESILIENCE_INSTANCE).getCircuitBreakerConfig();

    assertThat(circuitBreaker.getSlidingWindowSize()).isEqualTo(10);
    assertThat(circuitBreaker.getMinimumNumberOfCalls()).isEqualTo(5);
    assertThat(circuitBreaker.getFailureRateThreshold()).isEqualTo(50);
    assertThat(circuitBreaker.getPermittedNumberOfCallsInHalfOpenState()).isOne();
  }

  /** La excepción con la que RestClient avisa que mockapi respondió con ese estado. */
  private static RestClientResponseException respondedWith(HttpStatus status) {
    byte[] noBody = new byte[0];
    if (status.is5xxServerError()) {
      return HttpServerErrorException.create(
          status, status.getReasonPhrase(), HttpHeaders.EMPTY, noBody, null);
    }
    return HttpClientErrorException.create(
        status, status.getReasonPhrase(), HttpHeaders.EMPTY, noBody, null);
  }
}
