package mx.com.liverpool.customerorders.search.application;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import mx.com.liverpool.customerorders.search.application.port.out.SearchKind;
import mx.com.liverpool.customerorders.search.application.port.out.SearchMonitor;

/** Corre cada búsqueda y guarda cómo terminó. */
public class RecordingSearchMonitor implements SearchMonitor {

  private final List<Measurement> measurements = new ArrayList<>();

  /**
   * Devuelve las búsquedas registradas.
   *
   * @return lo que se registró de cada una, en orden
   */
  public synchronized List<Measurement> measurements() {
    return List.copyOf(measurements);
  }

  @Override
  public synchronized <T> List<T> measure(SearchKind kind, Supplier<List<T>> search) {
    List<T> results;
    try {
      results = search.get();
    } catch (RuntimeException failure) {
      measurements.add(new Measurement(kind, -1));
      throw failure;
    }
    measurements.add(new Measurement(kind, results.size()));
    return results;
  }

  /**
   * Lo que se registró de una búsqueda.
   *
   * @param kind qué se buscó
   * @param results cuántos resultados trajo, o -1 si falló
   */
  public record Measurement(SearchKind kind, int results) {}
}
