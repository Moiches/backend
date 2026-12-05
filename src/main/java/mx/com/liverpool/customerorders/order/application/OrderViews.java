package mx.com.liverpool.customerorders.order.application;

import mx.com.liverpool.customerorders.order.application.port.in.OrderItemView;
import mx.com.liverpool.customerorders.order.application.port.in.OrderView;
import mx.com.liverpool.customerorders.order.domain.EstimatedDeliveryDate;
import mx.com.liverpool.customerorders.order.domain.ItemDetail;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.order.domain.OrderItem;

/** Convierte los pedidos del dominio en las vistas que devuelven los puertos de entrada. */
final class OrderViews {

  private OrderViews() {}

  static OrderView toView(Order order) {
    return new OrderView(
        order.number(),
        order.customerId(),
        order.salesChannel(),
        order.estimatedDeliveryDate().map(EstimatedDeliveryDate::value).orElse(null),
        order.store().name(),
        order.items().stream().map(OrderViews::toView).toList());
  }

  static OrderItemView toView(OrderItem item) {
    ItemDetail detail = item.detail().orElse(null);
    if (detail == null) {
      return new OrderItemView(item.id().value(), item.sku().value(), false, null, null, null);
    }
    return new OrderItemView(
        item.id().value(),
        item.sku().value(),
        true,
        detail.quantity(),
        detail.displayName(),
        detail.deliveryStatus().value());
  }
}
