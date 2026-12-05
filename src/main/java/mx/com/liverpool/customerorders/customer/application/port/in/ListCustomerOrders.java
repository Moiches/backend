package mx.com.liverpool.customerorders.customer.application.port.in;

import mx.com.liverpool.customerorders.order.application.port.in.OrderView;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;

/**
 * Caso de uso para listar los pedidos de un cliente.
 *
 * <p>Vive en Clientes porque responde que el cliente no existe; los pedidos los consulta a
 * Pedidos por su puerto de entrada.
 */
public interface ListCustomerOrders {

  /**
   * Lista los pedidos de un cliente, con sus artículos, ordenados por número de pedido como
   * texto.
   *
   * @param customerId identificador del cliente
   * @param pageRequest la página que se pide
   * @return la página de pedidos; vacía si el cliente no tiene pedidos
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException si el
   *     cliente no existe
   */
  Page<OrderView> listOrders(CustomerId customerId, PageRequest pageRequest);
}
