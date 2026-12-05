package mx.com.liverpool.customerorders.shared.config;

import java.time.Clock;
import java.time.ZoneOffset;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * El reloj de la aplicación.
 *
 * <p>Marca la hora en UTC y en milisegundos, la misma precisión con la que MongoDB guarda las
 * fechas: así un instante se lee igual que como se escribió.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

  /**
   * Crea el reloj.
   *
   * @return el reloj del sistema en UTC, con precisión de milisegundos
   */
  @Bean
  public Clock clock() {
    return Clock.tickMillis(ZoneOffset.UTC);
  }
}
