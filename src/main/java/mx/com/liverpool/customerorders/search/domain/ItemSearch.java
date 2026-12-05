package mx.com.liverpool.customerorders.search.domain;

import java.util.Objects;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;

/**
 * Una búsqueda de artículos por su nombre. Coincide exacta, por prefijo o con un error de
 * ortografía, igual que la tienda en {@link OrderSearch}.
 *
 * @param displayName nombre del artículo o su inicio
 * @param limit máximo de resultados
 */
public record ItemSearch(SearchTerm displayName, ResultLimit limit) {

  /** Crea la búsqueda. */
  public ItemSearch {
    Objects.requireNonNull(displayName, "displayName");
    Objects.requireNonNull(limit, "limit");
  }

  /**
   * Revisa y normaliza los parámetros de una búsqueda de artículos.
   *
   * @param displayName nombre del artículo o su inicio
   * @param limit máximo de resultados, o {@code null} para el de omisión
   * @return la búsqueda
   * @throws InvalidValueException si algún parámetro falta o no es válido
   */
  public static ItemSearch of(String displayName, Integer limit) {
    return new ItemSearch(SearchTerm.of("displayName", displayName), ResultLimit.of(limit));
  }
}
