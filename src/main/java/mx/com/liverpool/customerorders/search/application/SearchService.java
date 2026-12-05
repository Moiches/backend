package mx.com.liverpool.customerorders.search.application;

import java.util.List;
import java.util.Objects;
import mx.com.liverpool.customerorders.order.application.port.in.OrderItemView;
import mx.com.liverpool.customerorders.order.application.port.in.OrderView;
import mx.com.liverpool.customerorders.order.application.port.in.QueryOrders;
import mx.com.liverpool.customerorders.search.application.port.in.RebuildSearchProjection;
import mx.com.liverpool.customerorders.search.application.port.in.RebuiltProjection;
import mx.com.liverpool.customerorders.search.application.port.in.SearchItems;
import mx.com.liverpool.customerorders.search.application.port.in.SearchOrders;
import mx.com.liverpool.customerorders.search.application.port.out.ProjectionChanges;
import mx.com.liverpool.customerorders.search.application.port.out.SearchKind;
import mx.com.liverpool.customerorders.search.application.port.out.SearchMonitor;
import mx.com.liverpool.customerorders.search.application.port.out.SearchProjection;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import mx.com.liverpool.customerorders.search.domain.SearchableItem;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;

/**
 * Los casos de uso de Búsqueda: buscar pedidos y artículos, y reconstruir la proyección.
 *
 * <p>La proyección sale de la copia local de Pedidos, que se lee por su puerto de entrada
 * {@link QueryOrders} y nunca de su base (ADR-0014). Los artículos sin detalle quedan fuera,
 * porque no tienen nombre que buscar.
 */
public final class SearchService implements SearchOrders, SearchItems, RebuildSearchProjection {

  private final QueryOrders queryOrders;
  private final SearchProjection projection;
  private final SearchMonitor monitor;

  /**
   * Crea el servicio.
   *
   * @param queryOrders las consultas sobre la copia local de los pedidos
   * @param projection la proyección de búsqueda
   * @param monitor dónde se registran las métricas de cada búsqueda
   */
  public SearchService(
      QueryOrders queryOrders, SearchProjection projection, SearchMonitor monitor) {
    this.queryOrders = Objects.requireNonNull(queryOrders, "queryOrders");
    this.projection = Objects.requireNonNull(projection, "projection");
    this.monitor = Objects.requireNonNull(monitor, "monitor");
  }

  @Override
  public List<SearchableOrder> searchOrders(OrderSearch search) {
    Objects.requireNonNull(search, "search");
    return monitor.measure(SearchKind.ORDERS, () -> projection.findOrders(search));
  }

  @Override
  public List<SearchableItem> searchItems(ItemSearch search) {
    Objects.requireNonNull(search, "search");
    return monitor.measure(SearchKind.ITEMS, () -> projection.findItems(search));
  }

  @Override
  public RebuiltProjection rebuild() {
    List<OrderView> orders = queryOrders.listAll();
    List<SearchableOrder> searchableOrders =
        orders.stream().map(SearchService::toSearchable).toList();
    List<SearchableItem> searchableItems =
        orders.stream()
            .flatMap(
                order ->
                    order.items().stream()
                        .filter(OrderItemView::detailAvailable)
                        .map(item -> toSearchable(item, order)))
            .toList();
    ProjectionChanges changes = projection.replaceAll(searchableOrders, searchableItems);
    return new RebuiltProjection(
        searchableOrders.size(), searchableItems.size(), changes.written(), changes.deleted());
  }

  private static SearchableOrder toSearchable(OrderView order) {
    return new SearchableOrder(
        order.orderNumber(),
        order.customerId(),
        order.salesChannel(),
        order.estimatedDeliveryDate(),
        order.storeName());
  }

  private static SearchableItem toSearchable(OrderItemView item, OrderView order) {
    return new SearchableItem(
        item.itemId(),
        item.skuId(),
        item.displayName(),
        item.quantity(),
        item.deliveryStatus(),
        order.orderNumber());
  }
}
