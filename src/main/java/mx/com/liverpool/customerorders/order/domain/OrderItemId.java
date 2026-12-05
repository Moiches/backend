package mx.com.liverpool.customerorders.order.domain;

import java.util.Objects;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;

/**
 * Código de artículo: identifica un artículo dentro de su pedido. Se forma con el número de
 * pedido, un guion y el SKU, como {@code 3010091676-1132351437}. En el JSON se llama
 * {@code itemId}.
 *
 * @param orderNumber el pedido al que pertenece el artículo
 * @param sku el SKU del producto
 */
public record OrderItemId(OrderNumber orderNumber, Sku sku) {

  private static final String SEPARATOR = "-";

  /** Crea el código de artículo. */
  public OrderItemId {
    Objects.requireNonNull(orderNumber, "orderNumber");
    Objects.requireNonNull(sku, "sku");
  }

  /**
   * Interpreta el código de un artículo del pedido indicado.
   *
   * <p>Como el número de pedido puede tener guiones, el SKU es lo que sigue al número de pedido
   * y su guion, no lo que sigue al último guion.
   *
   * @param orderNumber el pedido que menciona al artículo
   * @param itemId el código de artículo
   * @return el código interpretado
   * @throws InvalidValueException si el código no es el número de ese pedido, un guion y un SKU
   *     válido
   */
  public static OrderItemId parse(OrderNumber orderNumber, String itemId) {
    String prefix = orderNumber.value() + SEPARATOR;
    if (itemId == null || !itemId.startsWith(prefix)) {
      throw new InvalidValueException(
          "itemId", "Debe empezar con el número de su pedido seguido de un guion.");
    }
    try {
      return new OrderItemId(orderNumber, new Sku(itemId.substring(prefix.length())));
    } catch (InvalidValueException invalidSku) {
      throw new InvalidValueException(
          "itemId", "Después del número de pedido y el guion debe ir un SKU válido.");
    }
  }

  /**
   * Devuelve el código tal como lo escribe el sistema de pedidos.
   *
   * @return el número de pedido, un guion y el SKU
   */
  public String value() {
    return orderNumber.value() + SEPARATOR + sku.value();
  }

  @Override
  public String toString() {
    return value();
  }
}
