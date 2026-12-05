package mx.com.liverpool.customerorders.customer.adapter.in.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import org.junit.jupiter.api.Test;

/** El recálculo de los pedidos de los clientes tras cada sincronización. */
class OrdersSynchronizedListenerTest {

  private static final Instant START = Instant.parse("2026-12-04T18:00:00Z");
  private static final OrdersSynchronized EVENT =
      new OrdersSynchronized(new SyncRun(START, START.plusSeconds(1), 8, 8, 0, 0, 0, 3));

  @Test
  void refreshesTheOrdersOfTheCustomers() {
    AtomicInteger refreshes = new AtomicInteger();
    OrdersSynchronizedListener listener =
        new OrdersSynchronizedListener(
            () -> {
              refreshes.incrementAndGet();
              return 1;
            });

    listener.onOrdersSynchronized(EVENT);

    assertThat(refreshes).hasValue(1);
  }

  @Test
  void failuresStayInTheLog() {
    OrdersSynchronizedListener listener =
        new OrdersSynchronizedListener(
            () -> {
              throw new IllegalStateException("MongoDB no responde");
            });

    assertThatNoException().isThrownBy(() -> listener.onOrdersSynchronized(EVENT));
  }
}
