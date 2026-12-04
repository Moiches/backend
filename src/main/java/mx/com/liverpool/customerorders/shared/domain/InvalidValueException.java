package mx.com.liverpool.customerorders.shared.domain;

/**
 * Un dato no cumple una regla del dominio.
 *
 * <p>El API la responde como 400 con el campo y el mensaje en {@code invalidFields}. Por eso el
 * mensaje está en español y nunca incluye el valor recibido, que puede ser un dato personal.
 */
public class InvalidValueException extends RuntimeException {

  private final String field;

  /**
   * Crea la excepción.
   *
   * @param field nombre del dato, el mismo que usa el contrato del API
   * @param message qué regla no cumple, en español
   */
  public InvalidValueException(String field, String message) {
    super(message);
    this.field = field;
  }

  /**
   * Devuelve el nombre del dato que no cumple la regla.
   *
   * @return el nombre del dato
   */
  public String field() {
    return field;
  }
}
