package mx.com.liverpool.customerorders.order.adapter.out.mongo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.domain.EstimatedDeliveryDate;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.order.domain.Store;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Un pedido en la colección {@code orders}, con sus artículos embebidos.
 *
 * <p>El {@code _id} es el número de pedido. La fecha estimada de entrega se guarda como texto ISO,
 * sin hora ni zona horaria, para que no cambie de día según dónde corra el servicio.
 *
 * @param orderRef número de pedido
 * @param userId identificador del cliente dueño del pedido
 * @param salesChannel canal de venta
 * @param estimatedDeliveryDate fecha estimada de entrega en ISO, o nula si no se conoce
 * @param storeName tienda, con un solo espacio entre palabras
 * @param items artículos del pedido, en el orden del sistema de pedidos
 */
@Document(OrderDocument.COLLECTION)
record OrderDocument(
    @Id String orderRef,
    String userId,
    SalesChannel salesChannel,
    String estimatedDeliveryDate,
    String storeName,
    List<OrderItemDocument> items) {

  static final String COLLECTION = "orders";
  static final String USER_ID = "userId";

  static OrderDocument from(Order order) {
    return new OrderDocument(
        order.number().value(),
        order.customerId().value(),
        order.salesChannel(),
        order.estimatedDeliveryDate().map(date -> date.value().toString()).orElse(null),
        order.store().name(),
        order.items().stream().map(OrderItemDocument::from).toList());
  }

  Order toOrder() {
    OrderNumber number = new OrderNumber(orderRef);
    return new Order(
        number,
        new CustomerId(userId),
        salesChannel,
        Optional.ofNullable(estimatedDeliveryDate)
            .map(LocalDate::parse)
            .map(EstimatedDeliveryDate::new),
        new Store(storeName),
        items.stream().map(item -> item.toOrderItem(number)).toList());
  }
}
