package mx.com.liverpool.customerorders.order.adapter.out.micrometer;

import static mx.com.liverpool.customerorders.order.adapter.out.micrometer.MicrometerSyncMonitor.CHANGES_METRIC;
import static mx.com.liverpool.customerorders.order.adapter.out.micrometer.MicrometerSyncMonitor.DURATION_METRIC;
import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import org.junit.jupiter.api.Test;

/** Las métricas de cada sincronización: duración por resultado y cambios en la copia. */
class MicrometerSyncMonitorTest {

  private static final Instant START = Instant.parse("2026-12-04T18:00:00Z");

  private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
  private final MicrometerSyncMonitor monitor = new MicrometerSyncMonitor(registry);

  @Test
  void registersItsMetricsFromTheStart() {
    assertThat(registry.find(DURATION_METRIC).timers()).hasSize(2);
    assertThat(registry.find(CHANGES_METRIC).counters())
        .hasSize(3)
        .allSatisfy(counter -> assertThat(counter.count()).isZero());
  }

  @Test
  void timesSuccessfulRunsAndCountsTheirChanges() {
    monitor.succeeded(new SyncRun(START, START.plusMillis(1_500), 8, 5, 2, 1, 0, 3));
    monitor.succeeded(new SyncRun(START, START.plusMillis(500), 8, 0, 1, 0, 0, 3));

    Timer success = registry.get(DURATION_METRIC).tag("outcome", "success").timer();
    assertThat(success.count()).isEqualTo(2);
    assertThat(success.totalTime(TimeUnit.MILLISECONDS)).isEqualTo(2_000);
    assertThat(changes("inserted")).isEqualTo(5);
    assertThat(changes("updated")).isEqualTo(3);
    assertThat(changes("deleted")).isEqualTo(1);
  }

  @Test
  void timesFailedRunsApart() {
    monitor.failed(Duration.ofSeconds(4), "mockapi no respondió en /pedidos.");

    assertThat(registry.get(DURATION_METRIC).tag("outcome", "failure").timer().count()).isOne();
    assertThat(registry.get(DURATION_METRIC).tag("outcome", "success").timer().count()).isZero();
  }

  private double changes(String change) {
    return registry.get(CHANGES_METRIC).tag("change", change).counter().count();
  }
}
