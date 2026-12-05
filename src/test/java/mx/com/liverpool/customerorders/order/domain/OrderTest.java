package mx.com.liverpool.customerorders.order.domain;

import static mx.com.liverpool.customerorders.order.OrderFixtures.MARIA;
import static mx.com.liverpool.customerorders.order.OrderFixtures.SINGLE_ITEM;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITH_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.described;
import static mx.com.liverpool.customerorders.order.OrderFixtures.undescribed;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withDetail;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withoutDetail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import org.junit.jupiter.api.Test;

/** Reglas del pedido y sus artículos. */
class OrderTest {

  @Test
  void keepsTheItemsInTheOrderTheyArrived() {
    Order order = withDetail();

    assertThat(order.items())
        .extracting(item -> item.id().value())
        .containsExactly("3010091676-1132351437", "3010091676-1179743767");
    assertThat(order.store().name()).isEqualTo("L SANTA FE");
  }

  @Test
  void countsTheItemsWithoutDetail() {
    assertThat(withDetail().itemsWithoutDetail()).isZero();
    assertThat(withoutDetail().itemsWithoutDetail()).isEqualTo(2);
  }

  @Test
  void anItemWithoutDetailStillHasItsSku() {
    OrderItem item = withoutDetail().items().get(0);

    assertThat(item.detail()).isEmpty();
    assertThat(item.sku()).isEqualTo(new Sku("1132351437"));
  }

  @Test
  void rejectsAnItemOfAnotherOrder() {
    List<OrderItem> items = List.of(undescribed(SINGLE_ITEM, "749826482"));

    assertThatThrownBy(() -> order(items))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("632005897-749826482");
  }

  @Test
  void rejectsRepeatedItems() {
    OrderItem item = undescribed(WITH_DETAIL, "1132351437");
    OrderItem sameItemWithDetail = described(WITH_DETAIL, "1132351437", 1, "Pantalón", "Listo");

    assertThatThrownBy(() -> order(List.of(item, sameItemWithDetail)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("repite");
  }

  @Test
  void canHaveNoItemsAndNoEstimatedDeliveryDate() {
    Order order =
        new Order(
            WITH_DETAIL,
            MARIA,
            SalesChannel.ONLINE,
            Optional.empty(),
            new Store("L SANTA FE"),
            List.of());

    assertThat(order.items()).isEmpty();
    assertThat(order.estimatedDeliveryDate()).isEmpty();
  }

  @Test
  void keepsItsOwnCopyOfTheItems() {
    List<OrderItem> items = new ArrayList<>(withDetail().items());
    Order order = order(items);

    items.clear();

    assertThat(order.items()).hasSize(2);
  }

  private static Order order(List<OrderItem> items) {
    Order base = withDetail();
    return new Order(
        base.number(),
        base.customerId(),
        base.salesChannel(),
        base.estimatedDeliveryDate(),
        base.store(),
        items);
  }
}
