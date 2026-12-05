package mx.com.liverpool.customerorders.order.domain;

import java.util.Objects;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import mx.com.liverpool.customerorders.shared.domain.Texts;

/**
 * Detalle del artículo: lo que el sistema de pedidos informa de un artículo además de su SKU.
 *
 * <p>El nombre se guarda tal como lo escribe el sistema de pedidos, con sus erratas, salvo los
 * espacios repetidos, que se reducen a uno.
 *
 * @param quantity cantidad comprada, mayor que 0
 * @param displayName nombre del artículo
 * @param deliveryStatus estado de entrega del artículo
 */
public record ItemDetail(int quantity, String displayName, DeliveryStatus deliveryStatus) {

  /** Largo máximo del nombre del artículo. */
  public static final int MAX_DISPLAY_NAME_LENGTH = 200;

  /**
   * Crea el detalle.
   *
   * @throws InvalidValueException si la cantidad no es mayor que 0, o si el nombre falta, queda
   *     vacío o rebasa {@value #MAX_DISPLAY_NAME_LENGTH} caracteres
   */
  public ItemDetail {
    if (quantity < 1) {
      throw new InvalidValueException("quantity", "Debe ser mayor que 0.");
    }
    displayName = Texts.requiredSingleSpaced("displayName", displayName, MAX_DISPLAY_NAME_LENGTH);
    Objects.requireNonNull(deliveryStatus, "deliveryStatus");
  }
}
