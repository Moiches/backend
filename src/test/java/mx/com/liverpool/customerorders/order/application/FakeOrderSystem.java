package mx.com.liverpool.customerorders.order.application;

import java.util.List;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystem;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystemException;
import mx.com.liverpool.customerorders.order.domain.Order;

/** Sistema de pedidos de prueba: entrega lo que se le indique, o falla. */
public class FakeOrderSystem implements OrderSystem {

  private DownloadedOrders next = new DownloadedOrders(List.of(), 0, 0);
  private OrderSystemException failure;
  private int downloads;

  /**
   * Hace que las siguientes descargas entreguen estos pedidos, todos válidos.
   *
   * @param orders los pedidos
   */
  public synchronized void willReturn(List<Order> orders) {
    willReturn(new DownloadedOrders(orders, orders.size(), 0));
  }

  /**
   * Hace que las siguientes descargas entreguen este resultado.
   *
   * @param downloaded el resultado
   */
  public synchronized void willReturn(DownloadedOrders downloaded) {
    next = downloaded;
    failure = null;
  }

  /**
   * Hace que las siguientes descargas fallen.
   *
   * @param message qué falló
   */
  public synchronized void willFail(String message) {
    failure = new OrderSystemException(message);
  }

  /**
   * Cuenta las descargas que se pidieron.
   *
   * @return las descargas
   */
  public synchronized int downloads() {
    return downloads;
  }

  @Override
  public synchronized DownloadedOrders download() {
    downloads++;
    if (failure != null) {
      throw failure;
    }
    return next;
  }
}
