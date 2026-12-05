package mx.com.liverpool.customerorders.customer.application.port.in;

/** Caso de uso para recalcular {@code orders} de todos los clientes tras una sincronización. */
public interface RefreshCustomerOrders {

  /**
   * Deja a cada cliente con los números de pedido que tiene en la copia local de pedidos.
   *
   * @return cuántos clientes cambiaron
   */
  int refreshOrders();
}
