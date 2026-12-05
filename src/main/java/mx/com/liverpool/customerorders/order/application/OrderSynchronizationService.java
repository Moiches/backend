package mx.com.liverpool.customerorders.order.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;
import mx.com.liverpool.customerorders.order.application.port.in.OrderSystemUnavailableException;
import mx.com.liverpool.customerorders.order.application.port.in.QuerySyncStatus;
import mx.com.liverpool.customerorders.order.application.port.in.SyncInProgressException;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import mx.com.liverpool.customerorders.order.application.port.in.SynchronizeOrders;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.order.application.port.out.OrderChanges;
import mx.com.liverpool.customerorders.order.application.port.out.OrderEvents;
import mx.com.liverpool.customerorders.order.application.port.out.OrderRepository;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystem;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystemException;
import mx.com.liverpool.customerorders.order.application.port.out.SyncLock;
import mx.com.liverpool.customerorders.order.application.port.out.SyncMonitor;
import mx.com.liverpool.customerorders.order.application.port.out.SyncRunRepository;
import mx.com.liverpool.customerorders.order.domain.Order;

/**
 * Sincroniza la copia local de los pedidos con el sistema de pedidos (ADR-0001).
 *
 * <p>Cada corrida toma el candado, descarga todo, reemplaza la copia solo si la descarga terminó
 * completa, guarda el resultado y publica {@link OrdersSynchronized}. Si el sistema de pedidos
 * falla, la copia no cambia y sigue sirviendo la última versión buena.
 */
public final class OrderSynchronizationService implements SynchronizeOrders, QuerySyncStatus {

  private final OrderSystem orderSystem;
  private final OrderRepository orders;
  private final SyncRunRepository runs;
  private final SyncLock lock;
  private final OrderEvents events;
  private final SyncMonitor monitor;
  private final Clock clock;

  /**
   * Crea el servicio.
   *
   * @param orderSystem de dónde se descargan los pedidos
   * @param orders dónde está la copia local
   * @param runs dónde queda el resultado de cada sincronización
   * @param lock el candado que evita corridas encimadas
   * @param events dónde se publican los eventos del módulo
   * @param monitor dónde se registran las métricas de cada sincronización
   * @param clock el reloj para el inicio y el fin de cada sincronización
   */
  public OrderSynchronizationService(
      OrderSystem orderSystem,
      OrderRepository orders,
      SyncRunRepository runs,
      SyncLock lock,
      OrderEvents events,
      SyncMonitor monitor,
      Clock clock) {
    this.orderSystem = Objects.requireNonNull(orderSystem, "orderSystem");
    this.orders = Objects.requireNonNull(orders, "orders");
    this.runs = Objects.requireNonNull(runs, "runs");
    this.lock = Objects.requireNonNull(lock, "lock");
    this.events = Objects.requireNonNull(events, "events");
    this.monitor = Objects.requireNonNull(monitor, "monitor");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  @Override
  public SyncRun synchronize() {
    return lock.runExclusively(this::synchronizeHoldingTheLock)
        .orElseThrow(SyncInProgressException::new);
  }

  @Override
  public Optional<SyncRun> lastSuccessfulRun() {
    return runs.findLastSucceeded();
  }

  private SyncRun synchronizeHoldingTheLock() {
    Instant startedAt = clock.instant();
    SyncRun run;
    try {
      run = replaceCopy(startedAt);
    } catch (OrderSystemException failure) {
      recordFailure(startedAt, failure.getMessage(), failure);
      throw new OrderSystemUnavailableException(failure);
    } catch (RuntimeException failure) {
      recordFailure(
          startedAt, "Error inesperado: " + failure.getClass().getSimpleName() + ".", failure);
      throw failure;
    }
    runs.saveSucceeded(run);
    monitor.succeeded(run);
    events.publish(new OrdersSynchronized(run));
    return run;
  }

  private SyncRun replaceCopy(Instant startedAt) {
    DownloadedOrders downloaded = orderSystem.download();
    OrderChanges changes = orders.replaceAll(downloaded.orders());
    return new SyncRun(
        startedAt,
        clock.instant(),
        downloaded.ordersReceived(),
        changes.inserted(),
        changes.updated(),
        changes.deleted(),
        downloaded.skipped(),
        itemsWithoutDetail(downloaded.orders()));
  }

  private void recordFailure(Instant startedAt, String reason, RuntimeException failure) {
    Instant failedAt = clock.instant();
    monitor.failed(Duration.between(startedAt, failedAt), reason);
    try {
      runs.saveFailed(startedAt, failedAt, reason);
    } catch (RuntimeException notSaved) {
      // Si tampoco se pudo guardar la falla, lo importante es la falla original.
      failure.addSuppressed(notSaved);
    }
  }

  private static int itemsWithoutDetail(List<Order> orders) {
    return orders.stream().mapToInt(Order::itemsWithoutDetail).sum();
  }
}
