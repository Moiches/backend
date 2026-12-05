package mx.com.liverpool.customerorders.search.application;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import mx.com.liverpool.customerorders.search.application.port.out.ProjectionChanges;
import mx.com.liverpool.customerorders.search.application.port.out.SearchProjection;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import mx.com.liverpool.customerorders.search.domain.SearchableItem;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;

/**
 * Proyección de búsqueda en memoria. Cuenta lo que cambia en cada reemplazo como la de MongoDB,
 * pero no compara textos: cada búsqueda devuelve lo que se le preparó con
 * {@link #willFind(List, List)}, hasta el límite, y queda registrada.
 */
public class InMemorySearchProjection implements SearchProjection {

  private final Map<String, SearchableOrder> orders = new TreeMap<>();
  private final Map<String, SearchableItem> items = new TreeMap<>();
  private final List<Object> searches = new ArrayList<>();
  private List<SearchableOrder> foundOrders = List.of();
  private List<SearchableItem> foundItems = List.of();
  private RuntimeException nextFailure;

  /**
   * Prepara lo que devolverán las búsquedas.
   *
   * @param orders los pedidos que encontrará cada búsqueda de pedidos
   * @param items los artículos que encontrará cada búsqueda de artículos
   */
  public synchronized void willFind(List<SearchableOrder> orders, List<SearchableItem> items) {
    this.foundOrders = List.copyOf(orders);
    this.foundItems = List.copyOf(items);
  }

  /**
   * Hace que la siguiente búsqueda falle, como si MongoDB no respondiera.
   *
   * @param failure el error que lanzará
   */
  public synchronized void failNextSearch(RuntimeException failure) {
    nextFailure = failure;
  }

  /** Vacía la proyección, olvida las búsquedas y deja de simular fallas. */
  public synchronized void clear() {
    orders.clear();
    items.clear();
    searches.clear();
    foundOrders = List.of();
    foundItems = List.of();
    nextFailure = null;
  }

  /**
   * Devuelve los pedidos de la proyección.
   *
   * @return los pedidos, ordenados por número de pedido como texto
   */
  public synchronized List<SearchableOrder> orders() {
    return List.copyOf(orders.values());
  }

  /**
   * Devuelve los artículos de la proyección.
   *
   * @return los artículos, ordenados por código de artículo
   */
  public synchronized List<SearchableItem> items() {
    return List.copyOf(items.values());
  }

  /**
   * Devuelve las búsquedas recibidas.
   *
   * @return las {@link OrderSearch} e {@link ItemSearch}, en orden
   */
  public synchronized List<Object> searches() {
    return List.copyOf(searches);
  }

  @Override
  public synchronized ProjectionChanges replaceAll(
      List<SearchableOrder> orders, List<SearchableItem> items) {
    ProjectionChanges orderChanges =
        replace(this.orders, orders, order -> order.orderNumber().value());
    ProjectionChanges itemChanges = replace(this.items, items, SearchableItem::itemId);
    return new ProjectionChanges(
        orderChanges.written() + itemChanges.written(),
        orderChanges.deleted() + itemChanges.deleted());
  }

  @Override
  public synchronized List<SearchableOrder> findOrders(OrderSearch search) {
    searched(search);
    return foundOrders.stream().limit(search.limit().value()).toList();
  }

  @Override
  public synchronized List<SearchableItem> findItems(ItemSearch search) {
    searched(search);
    return foundItems.stream().limit(search.limit().value()).toList();
  }

  private void searched(Object search) {
    searches.add(search);
    if (nextFailure != null) {
      RuntimeException failure = nextFailure;
      nextFailure = null;
      throw failure;
    }
  }

  private static <T> ProjectionChanges replace(
      Map<String, T> saved, List<T> received, Function<T, String> idOf) {
    Map<String, T> byId = new LinkedHashMap<>();
    received.forEach(value -> byId.put(idOf.apply(value), value));
    int written =
        (int)
            byId.entrySet().stream()
                .filter(entry -> !entry.getValue().equals(saved.get(entry.getKey())))
                .count();
    int deleted = (int) saved.keySet().stream().filter(id -> !byId.containsKey(id)).count();
    saved.clear();
    saved.putAll(byId);
    return new ProjectionChanges(written, deleted);
  }
}
