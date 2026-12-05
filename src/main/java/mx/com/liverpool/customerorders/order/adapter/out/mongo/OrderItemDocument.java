package mx.com.liverpool.customerorders.order.adapter.out.mongo;

import mx.com.liverpool.customerorders.order.domain.DeliveryStatus;
import mx.com.liverpool.customerorders.order.domain.ItemDetail;
import mx.com.liverpool.customerorders.order.domain.OrderItem;
import mx.com.liverpool.customerorders.order.domain.OrderItemId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;

/**
 * Un artículo embebido en un pedido de la colección {@code orders}.
 *
 * @param itemId código de artículo
 * @param skuId SKU, que también forma parte del código
 * @param quantity cantidad, o nula si el artículo no tiene detalle
 * @param displayName nombre, o nulo si el artículo no tiene detalle
 * @param deliveryStatus estado de entrega, o nulo si el artículo no tiene detalle
 */
record OrderItemDocument(
    String itemId, String skuId, Integer quantity, String displayName, String deliveryStatus) {

  static OrderItemDocument from(OrderItem item) {
    String itemId = item.id().value();
    String skuId = item.sku().value();
    return item.detail()
        .map(
            detail ->
                new OrderItemDocument(
                    itemId,
                    skuId,
                    detail.quantity(),
                    detail.displayName(),
                    detail.deliveryStatus().value()))
        .orElseGet(() -> new OrderItemDocument(itemId, skuId, null, null, null));
  }

  OrderItem toOrderItem(OrderNumber orderNumber) {
    OrderItemId id = OrderItemId.parse(orderNumber, itemId);
    if (quantity == null) {
      return OrderItem.withoutDetail(id);
    }
    return OrderItem.withDetail(
        id, new ItemDetail(quantity, displayName, new DeliveryStatus(deliveryStatus)));
  }
}
