package mx.com.liverpool.customerorders.order.adapter.out.micrometer;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.Objects;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import mx.com.liverpool.customerorders.order.application.port.out.SyncMonitor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Registra cada sincronización en las métricas de Micrometer y en el log.
 *
 * <ul>
 *   <li>{@code orders.sync}: cuánto tardó cada sincronización, con {@code outcome} igual a
 *       {@code success} o {@code failure}.
 *   <li>{@code orders.sync.changes}: pedidos que cambiaron en la copia local, con {@code change}
 *       igual a {@code inserted}, {@code updated} o {@code deleted}.
 * </ul>
 *
 * <p>Los registros omitidos se cuentan aparte, por motivo, en {@code orders.sync.dirty.data}.
 */
public final class MicrometerSyncMonitor implements SyncMonitor {

  static final String DURATION_METRIC = "orders.sync";
  static final String CHANGES_METRIC = "orders.sync.changes";

  private static final Logger logger = LoggerFactory.getLogger(MicrometerSyncMonitor.class);

  private final Timer succeeded;
  private final Timer failed;
  private final Counter inserted;
  private final Counter updated;
  private final Counter deleted;

  /**
   * Crea el monitor y registra sus métricas, en cero hasta la primera sincronización.
   *
   * @param registry dónde se registran las métricas
   */
  public MicrometerSyncMonitor(MeterRegistry registry) {
    Objects.requireNonNull(registry, "registry");
    this.succeeded = duration(registry, "success");
    this.failed = duration(registry, "failure");
    this.inserted = changes(registry, "inserted");
    this.updated = changes(registry, "updated");
    this.deleted = changes(registry, "deleted");
  }

  @Override
  public void succeeded(SyncRun run) {
    succeeded.record(run.duration());
    inserted.increment(run.inserted());
    updated.increment(run.updated());
    deleted.increment(run.deleted());
    logger
        .atInfo()
        .addKeyValue("durationMs", run.duration().toMillis())
        .addKeyValue("ordersReceived", run.ordersReceived())
        .addKeyValue("inserted", run.inserted())
        .addKeyValue("updated", run.updated())
        .addKeyValue("deleted", run.deleted())
        .addKeyValue("skipped", run.skipped())
        .addKeyValue("itemsWithoutDetail", run.itemsWithoutDetail())
        .log(
            "Pedidos sincronizados en {} ms: {} recibidos, {} nuevos, {} cambiados, {} borrados y"
                + " {} omitidos.",
            run.duration().toMillis(),
            run.ordersReceived(),
            run.inserted(),
            run.updated(),
            run.deleted(),
            run.skipped());
  }

  @Override
  public void failed(Duration elapsed, String reason) {
    failed.record(elapsed);
    logger
        .atWarn()
        .addKeyValue("durationMs", elapsed.toMillis())
        .addKeyValue("reason", reason)
        .log(
            "La sincronización de pedidos falló en {} ms y la copia no cambió: {}",
            elapsed.toMillis(),
            reason);
  }

  private static Timer duration(MeterRegistry registry, String outcome) {
    return Timer.builder(DURATION_METRIC)
        .description("Duración de cada sincronización de pedidos, por resultado")
        .tag("outcome", outcome)
        .register(registry);
  }

  private static Counter changes(MeterRegistry registry, String change) {
    return Counter.builder(CHANGES_METRIC)
        .description("Pedidos que cambiaron en la copia local, por tipo de cambio")
        .tag("change", change)
        .register(registry);
  }
}
