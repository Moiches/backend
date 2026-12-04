package mx.com.liverpool.customerorders.shared.domain;

/**
 * Reglas comunes para los textos que llegan al dominio.
 *
 * <p>Quitan los espacios de los extremos antes de revisar el texto, para que {@code " María "}
 * se guarde como {@code "María"}.
 */
public final class Texts {

  private Texts() {}

  /**
   * Revisa un texto obligatorio.
   *
   * @param field nombre del dato, para el mensaje de error
   * @param value el texto recibido
   * @param maxLength largo máximo, sin contar los espacios de los extremos
   * @return el texto sin espacios en los extremos
   * @throws InvalidValueException si falta, queda vacío o rebasa el largo máximo
   */
  public static String required(String field, String value, int maxLength) {
    if (value == null) {
      throw new InvalidValueException(field, "Es obligatorio.");
    }
    String stripped = value.strip();
    if (stripped.isEmpty()) {
      throw new InvalidValueException(field, "No debe estar vacío.");
    }
    if (stripped.length() > maxLength) {
      throw new InvalidValueException(
          field, "Debe tener como máximo " + maxLength + " caracteres.");
    }
    return stripped;
  }

  /**
   * Revisa un texto opcional: si llega, cumple las mismas reglas que uno obligatorio.
   *
   * @param field nombre del dato, para el mensaje de error
   * @param value el texto recibido, o {@code null} si no llegó
   * @param maxLength largo máximo, sin contar los espacios de los extremos
   * @return el texto sin espacios en los extremos, o {@code null} si no llegó
   * @throws InvalidValueException si llega vacío o rebasa el largo máximo
   */
  public static String optional(String field, String value, int maxLength) {
    return value == null ? null : required(field, value, maxLength);
  }
}
