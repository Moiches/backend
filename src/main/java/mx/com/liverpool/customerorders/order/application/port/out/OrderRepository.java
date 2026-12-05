package mx.com.liverpool.customerorders.order.application.port.out;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;

/**
 * Dónde se guarda la copia local de los pedidos.
 *
 * <p>Las consultas ordenan por número de pedido como texto.
 */
public interface OrderRepository {

  /**
   * Deja la copia igual a la descarga: agrega los pedidos nuevos, reemplaza los que cambiaron y
   * borra los que ya no llegaron. Los que no cambiaron no se escriben.
   *
   * @param orders todos los pedidos de una descarga completa, sin repetir número de pedido
   * @return cuántos pedidos se agregaron, cambiaron y borraron
   */
  OrderChanges replaceAll(List<Order> orders);

  /**
   * Busca un pedido.
   *
   * @param orderNumber número de pedido
   * @return el pedido, o vacío si la copia no lo tiene
   */
  Optional<Order> findByNumber(OrderNumber orderNumber);

  /**
   * Lista los pedidos de un cliente.
   *
   * @param customerId identificador del cliente
   * @param pageRequest la página que se pide
   * @return la página de pedidos
   */
  Page<Order> findByCustomer(CustomerId customerId, PageRequest pageRequest);

  /**
   * Busca los números de pedido de un cliente.
   *
   * @param customerId identificador del cliente
   * @return los números ordenados; vacía si no tiene pedidos
   */
  List<OrderNumber> findNumbersByCustomer(CustomerId customerId);

  /**
   * Agrupa los números de pedido por cliente.
   *
   * @return los números ordenados de cada cliente que tiene pedidos
   */
  Map<CustomerId, List<OrderNumber>> findNumbersGroupedByCustomer();

  /**
   * Lista todos los pedidos.
   *
   * @return los pedidos ordenados; vacía si la copia no tiene ninguno
   */
  List<Order> findAll();
}
