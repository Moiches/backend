package mx.com.liverpool.customerorders.order.application.port.out;

import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;

/**
 * Publica los eventos de Pedidos para los demás módulos.
 *
 * <p>Los oyentes corren en el mismo hilo, antes de que {@link #publish} regrese. Si uno falla,
 * el error se registra y no deshace lo que ya se guardó.
 */
public interface OrderEvents {

  /**
   * Avisa que terminó una sincronización.
   *
   * @param event el evento
   */
  void publish(OrdersSynchronized event);
}
