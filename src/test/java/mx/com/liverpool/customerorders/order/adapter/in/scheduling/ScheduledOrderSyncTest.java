package mx.com.liverpool.customerorders.order.adapter.in.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import mx.com.liverpool.customerorders.order.application.port.in.OrderSystemUnavailableException;
import mx.com.liverpool.customerorders.order.application.port.in.SyncInProgressException;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** La sincronización programada: ninguna falla detiene las vueltas siguientes. */
class ScheduledOrderSyncTest {

  private static final Instant START = Instant.parse("2026-12-04T18:00:00Z");

  @Test
  void synchronizesOnEachRound() {
    AtomicInteger rounds = new AtomicInteger();
    ScheduledOrderSync trigger =
        new ScheduledOrderSync(
            () -> {
              rounds.incrementAndGet();
              return new SyncRun(START, START.plusSeconds(1), 8, 8, 0, 0, 0, 3);
            });

    trigger.synchronize();
    trigger.synchronize();

    assertThat(rounds).hasValue(2);
  }

  @ParameterizedTest
  @MethodSource("failures")
  void noFailureEscapesTheRound(RuntimeException failure) {
    ScheduledOrderSync trigger =
        new ScheduledOrderSync(
            () -> {
              throw failure;
            });

    assertThatNoException().isThrownBy(trigger::synchronize);
  }

  static Stream<RuntimeException> failures() {
    return Stream.of(
        new SyncInProgressException(),
        new OrderSystemUnavailableException(new IllegalStateException("mockapi no respondió")),
        new IllegalStateException("error inesperado"));
  }
}
