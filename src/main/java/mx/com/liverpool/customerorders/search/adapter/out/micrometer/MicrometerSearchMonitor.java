package mx.com.liverpool.customerorders.search.adapter.out.micrometer;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import mx.com.liverpool.customerorders.search.application.port.out.SearchKind;
import mx.com.liverpool.customerorders.search.application.port.out.SearchMonitor;

/**
 * Registra cada búsqueda en el timer {@code search.queries} de Micrometer.
 *
 * <p>La etiqueta {@code type} dice qué se buscó, {@code orders} o {@code items}, y
 * {@code outcome}, cómo terminó: {@code results} si encontró algo, {@code empty} si no encontró
 * nada y {@code failure} si falló. Así salen la latencia de cada búsqueda y cuántas no
 * encontraron nada.
 *
 * <p>Lo que se buscó no se registra.
 */
public final class MicrometerSearchMonitor implements SearchMonitor {

  static final String METRIC = "search.queries";

  private final MeterRegistry registry;
  private final Map<SearchKind, Map<Outcome, Timer>> timers = new EnumMap<>(SearchKind.class);

  /**
   * Crea el monitor y registra sus timers, en cero hasta la primera búsqueda.
   *
   * @param registry dónde se registran las métricas
   */
  public MicrometerSearchMonitor(MeterRegistry registry) {
    this.registry = Objects.requireNonNull(registry, "registry");
    for (SearchKind kind : SearchKind.values()) {
      Map<Outcome, Timer> byOutcome = new EnumMap<>(Outcome.class);
      for (Outcome outcome : Outcome.values()) {
        byOutcome.put(outcome, timer(registry, kind, outcome));
      }
      timers.put(kind, byOutcome);
    }
  }

  @Override
  public <T> List<T> measure(SearchKind kind, Supplier<List<T>> search) {
    Timer.Sample sample = Timer.start(registry);
    List<T> results;
    try {
      results = search.get();
    } catch (RuntimeException failure) {
      sample.stop(timers.get(kind).get(Outcome.FAILURE));
      throw failure;
    }
    sample.stop(timers.get(kind).get(results.isEmpty() ? Outcome.EMPTY : Outcome.RESULTS));
    return results;
  }

  private static Timer timer(MeterRegistry registry, SearchKind kind, Outcome outcome) {
    return Timer.builder(METRIC)
        .description("Duración de cada búsqueda, por tipo y resultado")
        .tag("type", kind.name().toLowerCase(Locale.ROOT))
        .tag("outcome", outcome.name().toLowerCase(Locale.ROOT))
        .register(registry);
  }

  private enum Outcome {
    RESULTS,
    EMPTY,
    FAILURE
  }
}
