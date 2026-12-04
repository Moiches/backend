package mx.com.liverpool.customerorders.shared.domain;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Una página de una lista: sus elementos, la solicitud que la produjo y el total de elementos.
 *
 * @param content los elementos de la página
 * @param request la página que se pidió
 * @param totalElements el total de elementos de la lista completa
 * @param <T> el tipo de los elementos
 */
public record Page<T>(List<T> content, PageRequest request, long totalElements) {

  /**
   * Crea la página.
   *
   * @throws IllegalArgumentException si el total es negativo
   */
  public Page {
    content = List.copyOf(content);
    Objects.requireNonNull(request, "request");
    if (totalElements < 0) {
      throw new IllegalArgumentException("El total de elementos no puede ser negativo.");
    }
  }

  /**
   * Calcula el total de páginas de la lista completa.
   *
   * @return el total de páginas; 0 si la lista está vacía
   */
  public int totalPages() {
    long pages = (totalElements + request.size() - 1) / request.size();
    return (int) Math.min(pages, Integer.MAX_VALUE);
  }

  /**
   * Convierte los elementos de la página y conserva la paginación.
   *
   * @param mapper la conversión de cada elemento
   * @param <R> el tipo de los elementos convertidos
   * @return una página con los elementos convertidos
   */
  public <R> Page<R> map(Function<? super T, ? extends R> mapper) {
    List<R> mapped = content.stream().<R>map(mapper).toList();
    return new Page<>(mapped, request, totalElements);
  }
}
