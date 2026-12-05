package mx.com.liverpool.customerorders.order.application.port.in;

import java.time.LocalDate;
import java.util.List;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;

/**
 * Un pedido con sus artículos, tal como lo ven los adaptadores de entrada y los demás módulos.
 *
 * @param orderNumber número de pedido
 * @param customerId cliente dueño del pedido
 * @param salesChannel canal de venta
 * @param estimatedDeliveryDate fecha estimada de entrega, o {@code null} si el sistema de pedidos
 *     envió una fecha inválida
 * @param storeName tienda, con los espacios repetidos ya reducidos a uno
 * @param items artículos, en el orden en que los lista el sistema de pedidos
 */
public record OrderView(
    OrderNumber orderNumber,
    CustomerId customerId,
    SalesChannel salesChannel,
    LocalDate estimatedDeliveryDate,
    String storeName,
    List<OrderItemView> items) {

  /** Crea la vista con una copia de solo lectura de los artículos. */
  public OrderView {
    items = List.copyOf(items);
  }
}
