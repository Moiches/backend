package mx.com.liverpool.customerorders.search.domain;

import java.util.List;
import java.util.Objects;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;

/**
 * Lo que se escribió en un parámetro de búsqueda, ya normalizado con {@link SearchText}.
 *
 * @param normalized el texto normalizado: sin espacios en los extremos y nunca vacío
 */
public record SearchTerm(String normalized) {

  /** Largo mínimo del texto que se escribe. */
  public static final int MIN_LENGTH = 2;

  /** Largo máximo del texto que se escribe. */
  public static final int MAX_LENGTH = 100;

  /**
   * Crea el término a partir de un texto que ya está normalizado.
   *
   * @throws IllegalArgumentException si el texto está vacío o no está normalizado
   */
  public SearchTerm {
    Objects.requireNonNull(normalized, "normalized");
    if (normalized.isEmpty() || !normalized.equals(SearchText.normalize(normalized))) {
      throw new IllegalArgumentException("El término de búsqueda debe estar normalizado.");
    }
  }

  /**
   * Revisa y normaliza lo que se escribió en un parámetro de búsqueda.
   *
   * @param field nombre del parámetro, para el mensaje de error
   * @param text lo que se escribió
   * @return el término normalizado
   * @throws InvalidValueException si falta, si su largo está fuera de rango o si no tiene letras
   *     ni números
   */
  public static SearchTerm of(String field, String text) {
    if (text == null) {
      throw new InvalidValueException(field, "Es obligatorio.");
    }
    if (text.length() < MIN_LENGTH || text.length() > MAX_LENGTH) {
      throw new InvalidValueException(
          field, "Debe tener entre " + MIN_LENGTH + " y " + MAX_LENGTH + " caracteres.");
    }
    String normalized = SearchText.normalize(text);
    if (normalized.isEmpty()) {
      throw new InvalidValueException(field, "Debe tener al menos una letra o un número.");
    }
    return new SearchTerm(normalized);
  }

  /**
   * Devuelve el término sin espacios.
   *
   * @return la forma compacta
   */
  public String compact() {
    return normalized.replace(" ", "");
  }

  /**
   * Parte el término en palabras.
   *
   * @return las palabras, en el orden en que se escribieron
   */
  public List<String> words() {
    return List.of(normalized.split(" "));
  }
}
