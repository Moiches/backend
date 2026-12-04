package mx.com.liverpool.customerorders.shared.domain;

import java.util.regex.Pattern;

/**
 * Identificador de cliente: el código opaco con el que el sistema de pedidos reconoce a un
 * cliente y lo vincula con sus pedidos (ADR-0004).
 *
 * <p>No siempre es un UUID; por eso acepta de 1 a 64 letras sin acentos, dígitos, guiones y
 * guiones bajos. En el JSON se llama {@code userId}.
 *
 * @param value el identificador, tal como lo usa el sistema de pedidos
 */
public record CustomerId(String value) {

  private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{1,64}");

  /**
   * Crea el identificador.
   *
   * @throws InvalidValueException si no tiene el formato esperado
   */
  public CustomerId {
    if (value == null || !FORMAT.matcher(value).matches()) {
      throw new InvalidValueException(
          "userId",
          "Debe tener de 1 a 64 caracteres entre letras sin acentos, dígitos, - y _.");
    }
  }

  @Override
  public String toString() {
    return value;
  }
}
