package mx.com.liverpool.customerorders.search.adapter.in.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import mx.com.liverpool.customerorders.search.application.port.in.RebuiltProjection;
import org.junit.jupiter.api.Test;

/** La reconstrucción de la proyección de búsqueda tras cada sincronización. */
class ProjectionRebuildListenerTest {

  private static final Instant START = Instant.parse("2026-12-04T18:00:00Z");
  private static final OrdersSynchronized EVENT =
      new OrdersSynchronized(new SyncRun(START, START.plusSeconds(1), 8, 8, 0, 0, 0, 3));

  @Test
  void rebuildsTheProjection() {
    AtomicInteger rebuilds = new AtomicInteger();
    ProjectionRebuildListener listener =
        new ProjectionRebuildListener(
            () -> {
              rebuilds.incrementAndGet();
              return new RebuiltProjection(8, 11, 19, 0);
            });

    listener.onOrdersSynchronized(EVENT);

    assertThat(rebuilds).hasValue(1);
  }

  @Test
  void failuresStayInTheLog() {
    ProjectionRebuildListener listener =
        new ProjectionRebuildListener(
            () -> {
              throw new IllegalStateException("MongoDB no responde");
            });

    assertThatNoException().isThrownBy(() -> listener.onOrdersSynchronized(EVENT));
  }
}
