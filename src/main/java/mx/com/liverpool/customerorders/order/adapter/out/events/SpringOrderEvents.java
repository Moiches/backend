package mx.com.liverpool.customerorders.order.adapter.out.events;

import java.util.Objects;
import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;
import mx.com.liverpool.customerorders.order.application.port.out.OrderEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Publica los eventos de Pedidos como eventos de aplicación de Spring, en el mismo hilo.
 *
 * <p>Cuando se publica {@link OrdersSynchronized}, la copia ya quedó guardada. Si un oyente falla,
 * la falla queda en el log y la sincronización sigue siendo exitosa; la siguiente vuelve a
 * publicar el evento.
 */
public final class SpringOrderEvents implements OrderEvents {

  private static final Logger logger = LoggerFactory.getLogger(SpringOrderEvents.class);

  private final ApplicationEventPublisher publisher;

  /**
   * Crea el publicador.
   *
   * @param publisher el publicador de eventos de Spring
   */
  public SpringOrderEvents(ApplicationEventPublisher publisher) {
    this.publisher = Objects.requireNonNull(publisher, "publisher");
  }

  @Override
  public void publish(OrdersSynchronized event) {
    try {
      publisher.publishEvent(event);
    } catch (RuntimeException failure) {
      logger.error(
          "Un oyente de OrdersSynchronized falló; la copia de pedidos ya quedó guardada.",
          failure);
    }
  }
}
