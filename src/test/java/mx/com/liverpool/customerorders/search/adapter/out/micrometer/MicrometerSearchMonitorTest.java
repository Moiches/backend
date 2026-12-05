package mx.com.liverpool.customerorders.search.adapter.out.micrometer;

import static mx.com.liverpool.customerorders.search.adapter.out.micrometer.MicrometerSearchMonitor.METRIC;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.micrometer.core.instrument.MockClock;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import mx.com.liverpool.customerorders.search.application.port.out.SearchKind;
import org.junit.jupiter.api.Test;

/** La duración de cada búsqueda, por tipo y por resultado. */
class MicrometerSearchMonitorTest {

  private final MockClock clock = new MockClock();
  private final SimpleMeterRegistry registry =
      new SimpleMeterRegistry(SimpleConfig.DEFAULT, clock);
  private final MicrometerSearchMonitor monitor = new MicrometerSearchMonitor(registry);

  @Test
  void registersItsTimersFromTheStart() {
    assertThat(registry.find(METRIC).timers())
        .hasSize(6)
        .allSatisfy(timer -> assertThat(timer.count()).isZero());
  }

  @Test
  void timesSearchesWithResults() {
    List<String> results =
        monitor.measure(
            SearchKind.ORDERS,
            () -> {
              clock.add(Duration.ofMillis(40));
              return List.of("301009163489", "632005897");
            });

    assertThat(results).containsExactly("301009163489", "632005897");
    Timer timer = timer("orders", "results");
    assertThat(timer.count()).isOne();
    assertThat(timer.totalTime(TimeUnit.MILLISECONDS)).isEqualTo(40);
  }

  @Test
  void countsSearchesWithoutResultsApart() {
    monitor.measure(SearchKind.ITEMS, List::of);

    assertThat(timer("items", "empty").count()).isOne();
    assertThat(timer("items", "results").count()).isZero();
    assertThat(timer("orders", "empty").count()).isZero();
  }

  @Test
  void timesFailedSearchesAndLetsTheFailureThrough() {
    IllegalStateException failure = new IllegalStateException("MongoDB no responde");

    assertThatThrownBy(
            () ->
                monitor.measure(
                    SearchKind.ITEMS,
                    () -> {
                      throw failure;
                    }))
        .isSameAs(failure);
    assertThat(timer("items", "failure").count()).isOne();
  }

  private Timer timer(String type, String outcome) {
    return registry.get(METRIC).tag("type", type).tag("outcome", outcome).timer();
  }
}
