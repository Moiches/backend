package mx.com.liverpool.customerorders.customer.adapter.in.events;

import java.util.Objects;
import mx.com.liverpool.customerorders.customer.application.port.in.RefreshCustomerOrders;
import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;

/**
 * Recalcula {@code orders} de cada cliente al terminar una sincronización de pedidos.
 *
 * <p>Corre en el mismo hilo que la sincronización, así que cuando {@code POST /api/v1/sync}
 * responde, los clientes ya muestran sus pedidos. Si el recálculo falla, la falla queda en el log
 * sin tocar la sincronización ni a los demás oyentes, y la siguiente sincronización lo repite.
 */
public final class OrdersSynchronizedListener {

  private static final Logger logger = LoggerFactory.getLogger(OrdersSynchronizedListener.class);

  private final RefreshCustomerOrders refreshCustomerOrders;

  /**
   * Crea el oyente.
   *
   * @param refreshCustomerOrders el caso de uso que recalcula los pedidos de los clientes
   */
  public OrdersSynchronizedListener(RefreshCustomerOrders refreshCustomerOrders) {
    this.refreshCustomerOrders =
        Objects.requireNonNull(refreshCustomerOrders, "refreshCustomerOrders");
  }

  /**
   * Recalcula los pedidos de todos los clientes con la copia recién sincronizada.
   *
   * @param event la sincronización que terminó
   */
  @EventListener
  public void onOrdersSynchronized(OrdersSynchronized event) {
    try {
      int changed = refreshCustomerOrders.refreshOrders();
      logger
          .atInfo()
          .addKeyValue("customersChanged", changed)
          .log("Pedidos de los clientes recalculados: {} cliente(s) cambiaron.", changed);
    } catch (RuntimeException failure) {
      logger.error(
          "No se pudieron recalcular los pedidos de los clientes; la siguiente sincronización"
              + " lo intenta de nuevo.",
          failure);
    }
  }
}
