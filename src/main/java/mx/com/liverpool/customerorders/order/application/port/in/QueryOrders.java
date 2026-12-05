package mx.com.liverpool.customerorders.order.application.port.in;

import java.util.List;
import java.util.Map;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;

/**
 * Consultas sobre la copia local de los pedidos.
 *
 * <p>Los pedidos salen ordenados por número de pedido como texto, así que {@code 3010091676} va
 * antes que {@code 632005897}.
 */
public interface QueryOrders {

  /**
   * Consulta un pedido con sus artículos.
   *
   * @param orderNumber número de pedido
   * @return el pedido
   * @throws mx.com.liverpool.customerorders.order.domain.OrderNotFoundException si la copia local
   *     no lo tiene
   */
  OrderView get(OrderNumber orderNumber);

  /**
   * Lista los pedidos de un cliente, con sus artículos.
   *
   * @param customerId identificador del cliente
   * @param pageRequest la página que se pide
   * @return la página de pedidos; vacía si el cliente no tiene pedidos
   */
  Page<OrderView> listByCustomer(CustomerId customerId, PageRequest pageRequest);

  /**
   * Devuelve los números de pedido de un cliente.
   *
   * @param customerId identificador del cliente
   * @return los números ordenados como texto; vacía si no tiene pedidos
   */
  List<OrderNumber> orderNumbersOf(CustomerId customerId);

  /**
   * Devuelve los números de pedido de todos los clientes que tienen alguno.
   *
   * @return los números de cada cliente, ordenados como texto; un cliente sin pedidos no aparece
   */
  Map<CustomerId, List<OrderNumber>> orderNumbersByCustomer();

  /**
   * Lista todos los pedidos de la copia local, con sus artículos. Búsqueda la usa para
   * reconstruir su proyección.
   *
   * @return los pedidos; vacía si la copia no tiene ninguno
   */
  List<OrderView> listAll();
}
