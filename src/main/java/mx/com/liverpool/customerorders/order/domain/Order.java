package mx.com.liverpool.customerorders.order.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;

/**
 * Pedido: compra que un cliente hace por un canal de venta. Es la raíz del agregado que incluye
 * sus artículos.
 *
 * <p>Pertenece al sistema de pedidos: este servicio guarda una copia de solo lectura que se
 * sincroniza (ADR-0001). Reglas que protege:
 *
 * <ul>
 *   <li>Cada artículo es de este pedido: su código empieza con el número de pedido.
 *   <li>Un artículo no se repite dentro del pedido.
 * </ul>
 *
 * @param number número de pedido
 * @param customerId cliente dueño del pedido
 * @param salesChannel canal de venta
 * @param estimatedDeliveryDate fecha estimada de entrega, o vacía si el sistema de pedidos envió
 *     una fecha inválida
 * @param store tienda asociada al pedido
 * @param items artículos, en el orden en que los lista el sistema de pedidos
 */
public record Order(
    OrderNumber number,
    CustomerId customerId,
    SalesChannel salesChannel,
    Optional<EstimatedDeliveryDate> estimatedDeliveryDate,
    Store store,
    List<OrderItem> items) {

  /**
   * Crea el pedido.
   *
   * @throws IllegalArgumentException si un artículo es de otro pedido o se repite
   */
  public Order {
    Objects.requireNonNull(number, "number");
    Objects.requireNonNull(customerId, "customerId");
    Objects.requireNonNull(salesChannel, "salesChannel");
    Objects.requireNonNull(estimatedDeliveryDate, "estimatedDeliveryDate");
    Objects.requireNonNull(store, "store");
    items = List.copyOf(items);
    checkItems(number, items);
  }

  /**
   * Cuenta los artículos que el pedido menciona pero que el sistema de pedidos no describe.
   *
   * @return los artículos sin detalle
   */
  public int itemsWithoutDetail() {
    return (int) items.stream().filter(item -> item.detail().isEmpty()).count();
  }

  private static void checkItems(OrderNumber number, List<OrderItem> items) {
    Set<OrderItemId> ids = new HashSet<>();
    for (OrderItem item : items) {
      if (!item.id().orderNumber().equals(number)) {
        throw new IllegalArgumentException(
            "El artículo " + item.id() + " no es del pedido " + number + ".");
      }
      if (!ids.add(item.id())) {
        throw new IllegalArgumentException(
            "El pedido " + number + " repite el artículo " + item.id() + ".");
      }
    }
  }
}
