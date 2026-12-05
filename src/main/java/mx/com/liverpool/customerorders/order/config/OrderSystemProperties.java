package mx.com.liverpool.customerorders.order.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Propiedades del sistema de pedidos, bajo el prefijo {@code app.order-system}.
 *
 * <p>Los reintentos y el circuit breaker de mockapi se configuran aparte, en la instancia
 * {@code orderSystem} de {@code resilience4j}.
 *
 * @param source de dónde se descargan los pedidos
 * @param baseUrl la URL base de mockapi, terminada en {@code /api/v1}
 * @param pageSize registros por página al descargar de mockapi
 * @param maxPages páginas llenas que se aceptan por colección; si hay más, la descarga falla
 * @param connectTimeout cuánto esperar a que se abra la conexión con mockapi
 * @param readTimeout cuánto esperar cada respuesta de mockapi
 */
@Validated
@ConfigurationProperties(prefix = "app.order-system")
public record OrderSystemProperties(
    @NotNull Source source,
    @NotNull URI baseUrl,
    @Positive int pageSize,
    @Positive int maxPages,
    @NotNull Duration connectTimeout,
    @NotNull Duration readTimeout) {

  /** De dónde se descargan los pedidos. */
  public enum Source {

    /** El sistema de pedidos en mockapi, por HTTP. En la configuración, {@code mockapi}. */
    MOCKAPI,

    /** La copia JSON del repositorio, sin red. En la configuración, {@code json-copy}. */
    JSON_COPY
  }
}
