package mx.com.liverpool.customerorders.search.adapter.in.events;

import java.util.Objects;
import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;
import mx.com.liverpool.customerorders.search.application.port.in.RebuildSearchProjection;
import mx.com.liverpool.customerorders.search.application.port.in.RebuiltProjection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;

/**
 * Reconstruye la proyección de búsqueda al terminar una sincronización de pedidos.
 *
 * <p>Corre en el mismo hilo que la sincronización, así que cuando {@code POST /api/v1/sync}
 * responde, la proyección ya está escrita; el índice la alcanza unos instantes después. Si la
 * reconstrucción falla, la falla queda en el log sin tocar la sincronización ni a los demás
 * oyentes, y la siguiente sincronización la repite.
 */
public final class ProjectionRebuildListener {

  private static final Logger logger = LoggerFactory.getLogger(ProjectionRebuildListener.class);

  private final RebuildSearchProjection rebuildSearchProjection;

  /**
   * Crea el oyente.
   *
   * @param rebuildSearchProjection el caso de uso que reconstruye la proyección
   */
  public ProjectionRebuildListener(RebuildSearchProjection rebuildSearchProjection) {
    this.rebuildSearchProjection =
        Objects.requireNonNull(rebuildSearchProjection, "rebuildSearchProjection");
  }

  /**
   * Reconstruye la proyección con la copia recién sincronizada.
   *
   * @param event la sincronización que terminó
   */
  @EventListener
  public void onOrdersSynchronized(OrdersSynchronized event) {
    try {
      RebuiltProjection rebuilt = rebuildSearchProjection.rebuild();
      logger
          .atInfo()
          .addKeyValue("searchableOrders", rebuilt.orders())
          .addKeyValue("searchableItems", rebuilt.items())
          .addKeyValue("written", rebuilt.written())
          .addKeyValue("deleted", rebuilt.deleted())
          .log(
              "Proyección de búsqueda reconstruida: {} pedidos y {} artículos; {} escritos y {}"
                  + " borrados.",
              rebuilt.orders(),
              rebuilt.items(),
              rebuilt.written(),
              rebuilt.deleted());
    } catch (RuntimeException failure) {
      logger.error(
          "No se pudo reconstruir la proyección de búsqueda; la siguiente sincronización lo"
              + " intenta de nuevo.",
          failure);
    }
  }
}
