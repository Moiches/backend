package mx.com.liverpool.customerorders.order.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import mx.com.liverpool.customerorders.order.application.port.in.OrderView;
import mx.com.liverpool.customerorders.order.application.port.in.QueryOrders;
import mx.com.liverpool.customerorders.order.application.port.out.OrderRepository;
import mx.com.liverpool.customerorders.order.domain.OrderNotFoundException;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;

/** Consultas sobre la copia local de los pedidos. */
public final class OrderQueryService implements QueryOrders {

  private final OrderRepository repository;

  /**
   * Crea el servicio.
   *
   * @param repository dónde está la copia local de los pedidos
   */
  public OrderQueryService(OrderRepository repository) {
    this.repository = Objects.requireNonNull(repository, "repository");
  }

  @Override
  public OrderView get(OrderNumber orderNumber) {
    return repository
        .findByNumber(orderNumber)
        .map(OrderViews::toView)
        .orElseThrow(() -> new OrderNotFoundException(orderNumber));
  }

  @Override
  public Page<OrderView> listByCustomer(CustomerId customerId, PageRequest pageRequest) {
    return repository.findByCustomer(customerId, pageRequest).map(OrderViews::toView);
  }

  @Override
  public List<OrderNumber> orderNumbersOf(CustomerId customerId) {
    return repository.findNumbersByCustomer(customerId);
  }

  @Override
  public Map<CustomerId, List<OrderNumber>> orderNumbersByCustomer() {
    return repository.findNumbersGroupedByCustomer();
  }

  @Override
  public List<OrderView> listAll() {
    return repository.findAll().stream().map(OrderViews::toView).toList();
  }
}
