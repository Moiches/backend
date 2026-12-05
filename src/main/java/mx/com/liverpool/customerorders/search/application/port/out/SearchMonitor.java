package mx.com.liverpool.customerorders.search.application.port.out;

import java.util.List;
import java.util.function.Supplier;

/** Registra en las métricas cuánto tarda cada búsqueda y si encontró algo. */
public interface SearchMonitor {

  /**
   * Corre una búsqueda y registra su duración y su resultado: con resultados, sin resultados o
   * fallida.
   *
   * @param <T> el tipo de los resultados
   * @param kind qué se busca
   * @param search la búsqueda
   * @return los resultados de la búsqueda
   */
  <T> List<T> measure(SearchKind kind, Supplier<List<T>> search);
}
