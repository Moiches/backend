package mx.com.liverpool.customerorders.order.domain;

import java.util.regex.Pattern;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;

/**
 * SKU: código de un producto en el catálogo. El mismo SKU aparece en muchos pedidos. En el JSON
 * se llama {@code skuId}.
 *
 * <p>Acepta de 1 a 64 letras sin acentos, dígitos, guiones y guiones bajos, como
 * {@code 1132351437} o {@code ci55715674037}.
 *
 * @param value el SKU, tal como lo usa el sistema de pedidos
 */
public record Sku(String value) {

  private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{1,64}");

  /**
   * Crea el SKU.
   *
   * @throws InvalidValueException si no tiene el formato esperado
   */
  public Sku {
    if (value == null || !FORMAT.matcher(value).matches()) {
      throw new InvalidValueException(
          "skuId", "Debe tener de 1 a 64 caracteres entre letras sin acentos, dígitos, - y _.");
    }
  }

  @Override
  public String toString() {
    return value;
  }
}
