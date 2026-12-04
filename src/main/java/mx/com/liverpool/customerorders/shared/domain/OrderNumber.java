package mx.com.liverpool.customerorders.shared.domain;

import java.util.regex.Pattern;

/**
 * Número de pedido: el identificador de negocio de un pedido. En el JSON se llama
 * {@code orderRef}.
 *
 * <p>Acepta de 1 a 64 letras sin acentos, dígitos, guiones y guiones bajos, el mismo formato
 * que el contrato admite en la ruta de un pedido.
 *
 * @param value el número de pedido, tal como lo usa el sistema de pedidos
 */
public record OrderNumber(String value) {

  private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{1,64}");

  /**
   * Crea el número de pedido.
   *
   * @throws InvalidValueException si no tiene el formato esperado
   */
  public OrderNumber {
    if (value == null || !FORMAT.matcher(value).matches()) {
      throw new InvalidValueException(
          "orderRef",
          "Debe tener de 1 a 64 caracteres entre letras sin acentos, dígitos, - y _.");
    }
  }

  @Override
  public String toString() {
    return value;
  }
}
