package mx.com.liverpool.customerorders.order.adapter.in.web;

import mx.com.liverpool.customerorders.contract.OrdersApi;
import mx.com.liverpool.customerorders.contract.model.OrderDto;
import mx.com.liverpool.customerorders.order.application.port.in.QueryOrders;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * Atiende {@code /api/v1/orders/{orderRef}}: la consulta de un pedido de la copia local, con sus
 * artículos.
 */
@RestController
public class OrderController implements OrdersApi {

  private final QueryOrders orders;

  /**
   * Crea el controlador.
   *
   * @param orders las consultas sobre la copia local de los pedidos
   */
  public OrderController(QueryOrders orders) {
    this.orders = orders;
  }

  @Override
  public ResponseEntity<OrderDto> getOrder(String orderRef) {
    return ResponseEntity.ok(OrderWebMapper.toDto(orders.get(new OrderNumber(orderRef))));
  }
}
