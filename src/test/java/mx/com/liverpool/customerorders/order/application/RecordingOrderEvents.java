package mx.com.liverpool.customerorders.order.application;

import java.util.ArrayList;
import java.util.List;
import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;
import mx.com.liverpool.customerorders.order.application.port.out.OrderEvents;

/** Guarda los eventos publicados, en orden. */
public class RecordingOrderEvents implements OrderEvents {

  private final List<OrdersSynchronized> published = new ArrayList<>();

  /**
   * Devuelve los eventos publicados.
   *
   * @return los eventos, en orden
   */
  public synchronized List<OrdersSynchronized> published() {
    return List.copyOf(published);
  }

  @Override
  public synchronized void publish(OrdersSynchronized event) {
    published.add(event);
  }
}
