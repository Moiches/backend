package mx.com.liverpool.customerorders.order.adapter.out.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import org.junit.jupiter.api.Test;

/** La publicación de los eventos de Pedidos: un oyente que falla no tumba la sincronización. */
class SpringOrderEventsTest {

  private static final Instant START = Instant.parse("2026-12-04T18:00:00Z");
  private static final OrdersSynchronized EVENT =
      new OrdersSynchronized(new SyncRun(START, START.plusSeconds(1), 8, 8, 0, 0, 0, 3));

  @Test
  void publishesTheEventToSpring() {
    List<Object> published = new ArrayList<>();

    new SpringOrderEvents(published::add).publish(EVENT);

    assertThat(published).containsExactly(EVENT);
  }

  @Test
  void failingListenersDoNotFailTheSynchronization() {
    SpringOrderEvents events =
        new SpringOrderEvents(
            event -> {
              throw new IllegalStateException("oyente roto");
            });

    assertThatNoException().isThrownBy(() -> events.publish(EVENT));
  }
}
