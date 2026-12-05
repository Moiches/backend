package mx.com.liverpool.customerorders.search.application;

import static mx.com.liverpool.customerorders.order.OrderFixtures.MARIA;
import static mx.com.liverpool.customerorders.order.OrderFixtures.NON_UUID_CUSTOMER;
import static mx.com.liverpool.customerorders.order.OrderFixtures.NON_UUID_CUSTOMER_ORDER;
import static mx.com.liverpool.customerorders.order.OrderFixtures.PHYSICAL_STORE;
import static mx.com.liverpool.customerorders.order.OrderFixtures.SINGLE_ITEM;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITHOUT_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITH_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.ofNonUuidCustomer;
import static mx.com.liverpool.customerorders.order.OrderFixtures.physicalStore;
import static mx.com.liverpool.customerorders.order.OrderFixtures.singleItem;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withDetail;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withoutDetail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import mx.com.liverpool.customerorders.order.application.OrderQueryService;
import mx.com.liverpool.customerorders.search.application.RecordingSearchMonitor.Measurement;
import mx.com.liverpool.customerorders.search.application.port.in.RebuiltProjection;
import mx.com.liverpool.customerorders.search.application.port.out.SearchKind;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import mx.com.liverpool.customerorders.search.domain.SearchableItem;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * La reconstrucción de la proyección desde la copia local de Pedidos y las búsquedas, con sus
 * métricas, sobre fakes en memoria.
 */
class SearchServiceTest {

  private static final SearchableItem PANTALON =
      new SearchableItem(
          "3010091676-1132351437",
          "1132351437",
          "Pantalón Levi´s",
          3,
          "Compra en línea",
          WITH_DETAIL);

  private final InMemoryOrderRepository orderCopy = new InMemoryOrderRepository();
  private final InMemorySearchProjection projection = new InMemorySearchProjection();
  private final RecordingSearchMonitor monitor = new RecordingSearchMonitor();
  private final SearchService service =
      new SearchService(new OrderQueryService(orderCopy), projection, monitor);

  @BeforeEach
  void copyTheRealOrders() {
    orderCopy.replaceAll(
        List.of(
            withDetail(), withoutDetail(), singleItem(), physicalStore(), ofNonUuidCustomer()));
  }

  @Test
  void rebuildsTheProjectionWithEveryOrderAndTheItemsWithDetail() {
    RebuiltProjection rebuilt = service.rebuild();

    assertThat(rebuilt).isEqualTo(new RebuiltProjection(5, 5, 10, 0));
    assertThat(projection.orders())
        .extracting(SearchableOrder::orderNumber)
        .containsExactlyInAnyOrder(
            WITH_DETAIL, WITHOUT_DETAIL, SINGLE_ITEM, PHYSICAL_STORE, NON_UUID_CUSTOMER_ORDER);
    assertThat(projection.items())
        .extracting(SearchableItem::orderNumber)
        .containsOnly(WITH_DETAIL, PHYSICAL_STORE, NON_UUID_CUSTOMER_ORDER);
  }

  @Test
  void keepsWhatEachResultShows() {
    service.rebuild();

    assertThat(projection.orders())
        .contains(
            new SearchableOrder(
                WITH_DETAIL,
                MARIA,
                SalesChannel.ONLINE,
                LocalDate.of(2025, 12, 6),
                "L SANTA FE"));
    assertThat(projection.items()).contains(PANTALON);
  }

  @Test
  void rebuildingWithoutChangesWritesNothing() {
    service.rebuild();

    assertThat(service.rebuild()).isEqualTo(new RebuiltProjection(5, 5, 0, 0));
  }

  @Test
  void ordersThatAreGoneLeaveTheProjectionWithTheirItems() {
    service.rebuild();
    orderCopy.replaceAll(List.of(withoutDetail(), singleItem(), ofNonUuidCustomer()));

    RebuiltProjection rebuilt = service.rebuild();

    // Se van 3010091676 y 20251216366900020031, con sus dos artículos cada uno.
    assertThat(rebuilt).isEqualTo(new RebuiltProjection(3, 1, 0, 6));
  }

  @Test
  void searchesOrdersAndMeasuresTheSearch() {
    SearchableOrder monterrey =
        new SearchableOrder(
            NON_UUID_CUSTOMER_ORDER,
            NON_UUID_CUSTOMER,
            SalesChannel.ONLINE,
            LocalDate.of(2025, 12, 6),
            "Monterrey Centro");
    projection.willFind(List.of(monterrey), List.of());
    OrderSearch search = OrderSearch.of(null, null, "monterey", null);

    List<SearchableOrder> found = service.searchOrders(search);

    assertThat(found).containsExactly(monterrey);
    assertThat(projection.searches()).containsExactly(search);
    assertThat(monitor.measurements()).containsExactly(new Measurement(SearchKind.ORDERS, 1));
  }

  @Test
  void searchesItemsAndMeasuresSearchesWithoutResults() {
    ItemSearch search = ItemSearch.of("levis", null);

    List<SearchableItem> found = service.searchItems(search);

    assertThat(found).isEmpty();
    assertThat(projection.searches()).containsExactly(search);
    assertThat(monitor.measurements()).containsExactly(new Measurement(SearchKind.ITEMS, 0));
  }

  @Test
  void returnsNoMoreThanTheLimit() {
    projection.willFind(List.of(), List.of(PANTALON, PANTALON, PANTALON));

    assertThat(service.searchItems(ItemSearch.of("levis", 2))).hasSize(2);
  }

  @Test
  void measuresFailedSearchesAndLetsTheFailureThrough() {
    IllegalStateException failure = new IllegalStateException("MongoDB no responde");
    projection.failNextSearch(failure);
    OrderSearch search = OrderSearch.of("3010091676", null, null, null);

    assertThatThrownBy(() -> service.searchOrders(search)).isSameAs(failure);
    assertThat(monitor.measurements()).containsExactly(new Measurement(SearchKind.ORDERS, -1));
  }
}
