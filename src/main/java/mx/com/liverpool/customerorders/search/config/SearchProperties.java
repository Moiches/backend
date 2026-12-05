package mx.com.liverpool.customerorders.search.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Propiedades de la búsqueda, bajo el prefijo {@code app.search}.
 *
 * @param indexReadyTimeout cuánto esperar al arrancar a que los índices de búsqueda se puedan
 *     consultar; pasado el plazo, la aplicación arranca de todos modos
 */
@Validated
@ConfigurationProperties(prefix = "app.search")
public record SearchProperties(@NotNull Duration indexReadyTimeout) {}
