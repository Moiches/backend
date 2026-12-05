package mx.com.liverpool.customerorders.order.adapter.in.scheduling;

import java.util.Objects;
import mx.com.liverpool.customerorders.order.application.port.in.OrderSystemUnavailableException;
import mx.com.liverpool.customerorders.order.application.port.in.SyncInProgressException;
import mx.com.liverpool.customerorders.order.application.port.in.SynchronizeOrders;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Dispara la sincronización de pedidos al arrancar y cada {@code app.order-sync.interval}, 5
 * minutos de fábrica (ADR-0001). {@code POST /api/v1/sync} la dispara además a petición.
 *
 * <p>Si otra instancia ya está sincronizando, esta vuelta se salta. Si el sistema de pedidos no
 * responde, el monitor ya registró la falla y la siguiente vuelta lo intenta de nuevo.
 */
public final class ScheduledOrderSync {

  private static final Logger logger = LoggerFactory.getLogger(ScheduledOrderSync.class);

  private final SynchronizeOrders synchronizeOrders;

  /**
   * Crea el disparador.
   *
   * @param synchronizeOrders el caso de uso que sincroniza
   */
  public ScheduledOrderSync(SynchronizeOrders synchronizeOrders) {
    this.synchronizeOrders = Objects.requireNonNull(synchronizeOrders, "synchronizeOrders");
  }

  /** Sincroniza; una falla no detiene las vueltas siguientes. */
  @Scheduled(
      initialDelayString = "${app.order-sync.initial-delay}",
      fixedDelayString = "${app.order-sync.interval}")
  public void synchronize() {
    try {
      synchronizeOrders.synchronize();
    } catch (SyncInProgressException inProgress) {
      logger.info("Otra sincronización de pedidos está en curso; esta vuelta se salta.");
    } catch (OrderSystemUnavailableException unavailable) {
      // El monitor ya registró la falla; la copia conserva la última versión buena.
    } catch (RuntimeException failure) {
      logger.error("La sincronización programada de pedidos falló.", failure);
    }
  }
}
