package mx.com.liverpool.customerorders.order.application.port.in;

/**
 * Un artículo de un pedido, tal como lo ven los adaptadores de entrada y los demás módulos.
 *
 * <p>Si el sistema de pedidos no describe al artículo, {@code detailAvailable} es {@code false}
 * y la cantidad, el nombre y el estado de entrega son {@code null}.
 *
 * @param itemId código de artículo: el número de pedido, un guion y el SKU
 * @param skuId SKU del producto
 * @param detailAvailable si el sistema de pedidos tiene el detalle del artículo
 * @param quantity cantidad comprada, o {@code null} si no hay detalle
 * @param displayName nombre del artículo, o {@code null} si no hay detalle
 * @param deliveryStatus estado de entrega, o {@code null} si no hay detalle
 */
public record OrderItemView(
    String itemId,
    String skuId,
    boolean detailAvailable,
    Integer quantity,
    String displayName,
    String deliveryStatus) {}
