package mx.com.liverpool.customerorders.order.application;

import static mx.com.liverpool.customerorders.order.OrderFixtures.MARIA;
import static mx.com.liverpool.customerorders.order.OrderFixtures.PHYSICAL_STORE;
import static mx.com.liverpool.customerorders.order.OrderFixtures.SINGLE_ITEM;
import static mx.com.liverpool.customerorders.order.OrderFixtures.TOLUCA_CUSTOMER;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITHOUT_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITH_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.physicalStore;
import static mx.com.liverpool.customerorders.order.OrderFixtures.singleItem;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withDetail;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withoutDetail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import java.time.LocalDate;
import java.util.List;
import mx.com.liverpool.customerorders.order.application.port.in.OrderItemView;
import mx.com.liverpool.customerorders.order.application.port.in.OrderView;
import mx.com.liverpool.customerorders.order.domain.OrderNotFoundException;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Consultas sobre la copia local, con el repositorio en memoria. */
class OrderQueryServiceTest {

  private final InMemoryOrderRepository repository = new InMemoryOrderRepository();
  private final OrderQueryService service = new OrderQueryService(repository);

  @BeforeEach
  void copyTheRealOrders() {
    repository.replaceAll(List.of(singleItem(), physicalStore(), withoutDetail(), withDetail()));
  }

  @Test
  void showsAnOrderWithTheDetailOfItsItems() {
    OrderView order = service.get(WITH_DETAIL);

    assertThat(order.customerId()).isEqualTo(MARIA);
    assertThat(order.salesChannel()).isEqualTo(SalesChannel.ONLINE);
    assertThat(order.estimatedDeliveryDate()).isEqualTo(LocalDate.of(2025, 12, 6));
    assertThat(order.storeName()).isEqualTo("L SANTA FE");
    assertThat(order.items())
        .containsExactly(
            new OrderItemView(
                "3010091676-1132351437",
                "1132351437",
                true,
                3,
                "Pantalón Levi´s",
                "Compra en línea"),
            new OrderItemView(
                "3010091676-1179743767",
                "1179743767",
                true,
                4,
                "Vasos cristal 250ml",
                "Compra en tienda"));
  }

  @Test
  void showsItemsWithoutDetailWithOnlyTheirCodeAndSku() {
    OrderView order = service.get(SINGLE_ITEM);

    assertThat(order.items())
        .containsExactly(
            new OrderItemView("632005897-749826482", "749826482", false, null, null, null));
  }

  @Test
  void failsForAnOrderThatIsNotInTheCopy() {
    OrderNumber unknown = new OrderNumber("3010091677");

    assertThatThrownBy(() -> service.get(unknown))
        .isInstanceOf(OrderNotFoundException.class)
        .hasMessageContaining("3010091677");
  }

  @Test
  void listsTheOrdersOfTheCustomerSortedAsTextInPages() {
    Page<OrderView> first = service.listByCustomer(MARIA, new PageRequest(0, 2));
    Page<OrderView> second = service.listByCustomer(MARIA, new PageRequest(1, 2));

    assertThat(first.content())
        .extracting(OrderView::orderNumber)
        .containsExactly(WITH_DETAIL, WITHOUT_DETAIL);
    assertThat(second.content()).extracting(OrderView::orderNumber).containsExactly(SINGLE_ITEM);
    assertThat(first.totalElements()).isEqualTo(3);
  }

  @Test
  void customerWithoutOrdersHasAnEmptyList() {
    CustomerId withoutOrders = new CustomerId("sin-pedidos");

    assertThat(service.listByCustomer(withoutOrders, new PageRequest(0, 20)).content()).isEmpty();
    assertThat(service.orderNumbersOf(withoutOrders)).isEmpty();
  }

  @Test
  void givesTheOrderNumbersOfEachCustomer() {
    assertThat(service.orderNumbersOf(MARIA))
        .containsExactly(WITH_DETAIL, WITHOUT_DETAIL, SINGLE_ITEM);
    assertThat(service.orderNumbersByCustomer())
        .containsOnly(
            entry(MARIA, List.of(WITH_DETAIL, WITHOUT_DETAIL, SINGLE_ITEM)),
            entry(TOLUCA_CUSTOMER, List.of(PHYSICAL_STORE)));
  }

  @Test
  void listsEveryOrderWithItsItemsSortedAsText() {
    List<OrderView> orders = service.listAll();

    assertThat(orders)
        .extracting(OrderView::orderNumber)
        .containsExactly(PHYSICAL_STORE, WITH_DETAIL, WITHOUT_DETAIL, SINGLE_ITEM);
    assertThat(orders.get(1)).isEqualTo(service.get(WITH_DETAIL));
  }

  @Test
  void anEmptyCopyListsNoOrders() {
    repository.clear();

    assertThat(service.listAll()).isEmpty();
  }
}
