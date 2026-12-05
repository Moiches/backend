package mx.com.liverpool.customerorders.order.adapter.in.actuator;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;

/** El estado de la sincronización en la salud del servicio: siempre UP, con el detalle. */
class OrderSyncHealthIndicatorTest {

  private final Clock clock = Clock.fixed(Instant.parse("2026-12-04T18:07:30Z"), ZoneOffset.UTC);

  @Test
  void showsTheLastSuccessfulRunAndHowOldItIs() {
    SyncRun run =
        new SyncRun(
            Instant.parse("2026-12-04T18:00:00Z"),
            Instant.parse("2026-12-04T18:00:01.250Z"),
            8,
            8,
            0,
            0,
            1,
            3);

    Health health = new OrderSyncHealthIndicator(() -> Optional.of(run), clock).health();

    assertThat(health.getStatus()).isEqualTo(Status.UP);
    assertThat(health.getDetails())
        .containsEntry("lastSuccess", "2026-12-04T18:00:01.250Z")
        .containsEntry("age", "PT7M28S")
        .containsEntry("ordersReceived", 8)
        .containsEntry("skipped", 1);
  }

  @Test
  void isUpBeforeTheFirstSuccessfulRun() {
    Health health = new OrderSyncHealthIndicator(Optional::empty, clock).health();

    assertThat(health.getStatus()).isEqualTo(Status.UP);
    assertThat(health.getDetails()).containsEntry("lastSuccess", OrderSyncHealthIndicator.NONE);
  }

  @Test
  void isUpWhenTheHistoryCannotBeRead() {
    Health health =
        new OrderSyncHealthIndicator(
                () -> {
                  throw new IllegalStateException("MongoDB no responde");
                },
                clock)
            .health();

    assertThat(health.getStatus()).isEqualTo(Status.UP);
    assertThat(health.getDetails())
        .containsEntry("lastSuccess", OrderSyncHealthIndicator.UNKNOWN)
        .containsKey("error");
  }
}
