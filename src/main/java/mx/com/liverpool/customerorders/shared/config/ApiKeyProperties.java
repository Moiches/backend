package mx.com.liverpool.customerorders.shared.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Propiedades de seguridad del servicio, bajo el prefijo {@code app.security}.
 *
 * <p>La API key llega por la variable de entorno {@code API_KEY}. Si falta, la aplicación no
 * arranca: es mejor fallar al inicio que quedar abierta o inservible.
 *
 * @param apiKey la clave que los clientes deben enviar en el encabezado {@code X-API-Key}
 */
@Validated
@ConfigurationProperties(prefix = "app.security")
public record ApiKeyProperties(@NotBlank String apiKey) {

  /**
   * Describe las propiedades sin revelar la clave, por si terminan en un log.
   *
   * @return la descripción, con la clave enmascarada
   */
  @Override
  public String toString() {
    return "ApiKeyProperties[apiKey=****]";
  }
}
