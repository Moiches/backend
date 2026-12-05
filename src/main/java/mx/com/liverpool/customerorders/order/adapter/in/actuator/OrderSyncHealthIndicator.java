package mx.com.liverpool.customerorders.order.adapter.in.actuator;

import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.application.port.in.QuerySyncStatus;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;

/**
 * Muestra en {@code /actuator/health} la última sincronización exitosa: cuándo terminó, hace
 * cuánto y cuántos registros omitió.
 *
 * <p>Siempre responde {@code UP}: si el sistema de pedidos falla, el servicio sigue atendiendo con
 * la última copia buena (ADR-0001), así que no debe salir de readiness por eso. El retraso se
 * vigila con el detalle {@code age} y con las métricas de la sincronización.
 */
public final class OrderSyncHealthIndicator implements HealthIndicator {

  static final String NONE = "ninguna";
  static final String UNKNOWN = "desconocida";

  private final QuerySyncStatus querySyncStatus;
  private final Clock clock;

  /**
   * Crea el indicador.
   *
   * @param querySyncStatus la consulta de la última sincronización exitosa
   * @param clock el reloj con el que se calcula la antigüedad
   */
  public OrderSyncHealthIndicator(QuerySyncStatus querySyncStatus, Clock clock) {
    this.querySyncStatus = Objects.requireNonNull(querySyncStatus, "querySyncStatus");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  @Override
  public Health health() {
    Optional<SyncRun> lastSuccess;
    try {
      lastSuccess = querySyncStatus.lastSuccessfulRun();
    } catch (RuntimeException unreadable) {
      return Health.up().withDetail("lastSuccess", UNKNOWN).withException(unreadable).build();
    }
    if (lastSuccess.isEmpty()) {
      return Health.up().withDetail("lastSuccess", NONE).build();
    }
    SyncRun run = lastSuccess.get();
    Duration age =
        Duration.between(run.finishedAt(), clock.instant()).truncatedTo(ChronoUnit.SECONDS);
    return Health.up()
        .withDetail("lastSuccess", run.finishedAt().toString())
        .withDetail("age", age.toString())
        .withDetail("ordersReceived", run.ordersReceived())
        .withDetail("skipped", run.skipped())
        .build();
  }
}
