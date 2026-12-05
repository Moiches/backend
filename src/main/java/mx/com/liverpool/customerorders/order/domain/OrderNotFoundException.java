package mx.com.liverpool.customerorders.order.domain;

import mx.com.liverpool.customerorders.shared.domain.OrderNumber;

/** La copia local no tiene un pedido con el número buscado. */
public class OrderNotFoundException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param orderNumber el número que se buscó
   */
  public OrderNotFoundException(OrderNumber orderNumber) {
    super("No existe un pedido con el número " + orderNumber + ".");
  }
}
