package mx.com.liverpool.customerorders.order.application.port.out;

import java.util.List;
import mx.com.liverpool.customerorders.order.domain.Order;

/**
 * Una descarga completa del sistema de pedidos, ya traducida por la capa anticorrupción.
 *
 * @param orders los pedidos válidos, sin repetir número de pedido
 * @param ordersReceived pedidos que llegaron, válidos o no
 * @param skipped registros omitidos por datos inválidos, de pedidos o de artículos
 */
public record DownloadedOrders(List<Order> orders, int ordersReceived, int skipped) {

  /** Crea la descarga con una copia de solo lectura de los pedidos. */
  public DownloadedOrders {
    orders = List.copyOf(orders);
  }
}
