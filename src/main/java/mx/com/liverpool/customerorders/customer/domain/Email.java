package mx.com.liverpool.customerorders.customer.domain;

import java.util.Locale;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;

/**
 * Correo electrónico de un cliente.
 *
 * <p>Conserva las mayúsculas con las que llegó, pero es único sin distinguirlas: dos correos
 * que solo difieren en mayúsculas tienen la misma {@link #key() llave}.
 *
 * @param value el correo, sin espacios en los extremos
 */
public record Email(String value) {

  /** Largo máximo de un correo, según el RFC 5321. */
  public static final int MAX_LENGTH = 254;

  private static final String FIELD = "email";
  private static final String INVALID_FORMAT =
      "Debe ser una dirección de correo electrónico con formato correcto.";

  /**
   * Crea el correo.
   *
   * @throws InvalidValueException si falta, rebasa {@value #MAX_LENGTH} caracteres o no tiene
   *     la forma {@code usuario@dominio}
   */
  public Email {
    if (value == null) {
      throw new InvalidValueException(FIELD, "Es obligatorio.");
    }
    value = value.strip();
    if (value.length() > MAX_LENGTH) {
      throw new InvalidValueException(
          FIELD, "Debe tener como máximo " + MAX_LENGTH + " caracteres.");
    }
    int at = value.lastIndexOf('@');
    if (at < 1 || at == value.length() - 1 || containsWhitespace(value)) {
      throw new InvalidValueException(FIELD, INVALID_FORMAT);
    }
  }

  /**
   * Devuelve la llave con la que se revisa que el correo sea único: el correo en minúsculas.
   *
   * @return el correo en minúsculas
   */
  public String key() {
    return value.toLowerCase(Locale.ROOT);
  }

  @Override
  public String toString() {
    return value;
  }

  private static boolean containsWhitespace(String text) {
    return text.codePoints().anyMatch(Character::isWhitespace);
  }
}
