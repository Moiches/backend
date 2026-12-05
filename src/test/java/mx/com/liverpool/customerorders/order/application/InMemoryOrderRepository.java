package mx.com.liverpool.customerorders.order.application;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import mx.com.liverpool.customerorders.order.application.port.out.OrderChanges;
import mx.com.liverpool.customerorders.order.application.port.out.OrderRepository;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;

/**
 * Copia de pedidos en memoria, con las mismas reglas que la de MongoDB: orden por número de
 * pedido como texto y conteo de lo que se agrega, cambia y borra.
 */
public class InMemoryOrderRepository implements OrderRepository {

  private final Map<String, Order> orders = new TreeMap<>();
  private RuntimeException nextFailure;

  /**
   * Hace que el siguiente reemplazo de la copia falle, como si la base no respondiera.
   *
   * @param failure el error que lanzará
   */
  public synchronized void failNextReplace(RuntimeException failure) {
    nextFailure = failure;
  }

  /** Borra todos los pedidos y deja de simular fallas. */
  public synchronized void clear() {
    orders.clear();
    nextFailure = null;
  }

  @Override
  public synchronized OrderChanges replaceAll(List<Order> received) {
    if (nextFailure != null) {
      RuntimeException failure = nextFailure;
      nextFailure = null;
      throw failure;
    }
    Map<String, Order> byNumber = new LinkedHashMap<>();
    received.forEach(order -> byNumber.put(order.number().value(), order));
    int inserted = 0;
    int updated = 0;
    for (Order order : byNumber.values()) {
      Order current = orders.get(order.number().value());
      if (current == null) {
        inserted++;
      } else if (!current.equals(order)) {
        updated++;
      }
    }
    int deleted =
        (int) orders.keySet().stream().filter(key -> !byNumber.containsKey(key)).count();
    orders.clear();
    orders.putAll(byNumber);
    return new OrderChanges(inserted, updated, deleted);
  }

  @Override
  public synchronized Optional<Order> findByNumber(OrderNumber orderNumber) {
    return Optional.ofNullable(orders.get(orderNumber.value()));
  }

  @Override
  public synchronized Page<Order> findByCustomer(CustomerId customerId, PageRequest pageRequest) {
    List<Order> ofCustomer = ofCustomer(customerId);
    List<Order> content =
        ofCustomer.stream().skip(pageRequest.offset()).limit(pageRequest.size()).toList();
    return new Page<>(content, pageRequest, ofCustomer.size());
  }

  @Override
  public synchronized List<OrderNumber> findNumbersByCustomer(CustomerId customerId) {
    return ofCustomer(customerId).stream().map(Order::number).toList();
  }

  @Override
  public synchronized Map<CustomerId, List<OrderNumber>> findNumbersGroupedByCustomer() {
    Map<CustomerId, List<OrderNumber>> grouped = new LinkedHashMap<>();
    for (Order order : orders.values()) {
      grouped
          .computeIfAbsent(order.customerId(), customer -> new ArrayList<>())
          .add(order.number());
    }
    return grouped;
  }

  @Override
  public synchronized List<Order> findAll() {
    return List.copyOf(orders.values());
  }

  private List<Order> ofCustomer(CustomerId customerId) {
    return orders.values().stream()
        .filter(order -> order.customerId().equals(customerId))
        .toList();
  }
}
