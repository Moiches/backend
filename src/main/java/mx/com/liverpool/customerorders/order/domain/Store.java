package mx.com.liverpool.customerorders.order.domain;

import mx.com.liverpool.customerorders.shared.domain.Texts;

/**
 * Tienda: la tienda Liverpool asociada a un pedido. En el JSON se llama {@code storeName}.
 *
 * <p>El nombre se guarda con un solo espacio entre palabras: {@code "L  SANTA FE"} queda como
 * {@code "L SANTA FE"}.
 *
 * @param name el nombre de la tienda
 */
public record Store(String name) {

  /** Largo máximo del nombre de la tienda. */
  public static final int MAX_NAME_LENGTH = 200;

  /**
   * Crea la tienda.
   *
   * @throws mx.com.liverpool.customerorders.shared.domain.InvalidValueException si el nombre
   *     falta, queda vacío o rebasa {@value #MAX_NAME_LENGTH} caracteres
   */
  public Store {
    name = Texts.requiredSingleSpaced("storeName", name, MAX_NAME_LENGTH);
  }

  @Override
  public String toString() {
    return name;
  }
}
