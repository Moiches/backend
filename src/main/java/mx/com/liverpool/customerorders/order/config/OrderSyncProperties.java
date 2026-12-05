package mx.com.liverpool.customerorders.order.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Propiedades de la sincronización de pedidos, bajo el prefijo {@code app.order-sync}.
 *
 * <p>{@code app.order-sync.scheduled} enciende o apaga la sincronización programada; lo lee
 * {@link OrderSchedulingConfig} antes de crear sus beans.
 *
 * @param initialDelay cuánto esperar después de arrancar para la primera sincronización
 * @param interval cuánto esperar entre el fin de una sincronización y el inicio de la siguiente
 * @param lockAtMostFor a qué plazo se libera solo el candado de una instancia que murió
 *     sincronizando
 */
@Validated
@ConfigurationProperties(prefix = "app.order-sync")
public record OrderSyncProperties(
    @NotNull Duration initialDelay, @NotNull Duration interval, @NotNull Duration lockAtMostFor) {}
