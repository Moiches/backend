package mx.com.liverpool.customerorders.order.domain;

import mx.com.liverpool.customerorders.shared.domain.Texts;

/**
 * Estado de entrega del artículo: texto del sistema de pedidos que describe su situación, como
 * «Compra en línea» o «Pedido entregado». En el JSON se llama {@code deliveryStatus}.
 *
 * <p>Se guarda tal como llega, salvo los espacios repetidos, que se reducen a uno.
 *
 * @param value el estado de entrega
 */
public record DeliveryStatus(String value) {

  /** Largo máximo del estado de entrega. */
  public static final int MAX_LENGTH = 100;

  /**
   * Crea el estado de entrega.
   *
   * @throws mx.com.liverpool.customerorders.shared.domain.InvalidValueException si falta, queda
   *     vacío o rebasa {@value #MAX_LENGTH} caracteres
   */
  public DeliveryStatus {
    value = Texts.requiredSingleSpaced("deliveryStatus", value, MAX_LENGTH);
  }

  @Override
  public String toString() {
    return value;
  }
}
