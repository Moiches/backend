package mx.com.liverpool.customerorders.search.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import org.junit.jupiter.api.Test;

/** Las claves de búsqueda de los pedidos y artículos reales. */
class SearchableTest {

  private static final OrderNumber ORDER = new OrderNumber("3010091676");
  private static final CustomerId MARIA = new CustomerId("75c97531-abf5-4524-8107-90aa48d08efc");

  @Test
  void anOrderIsSearchedByItsNumberDateAndStore() {
    SearchableOrder order =
        new SearchableOrder(
            ORDER, MARIA, SalesChannel.ONLINE, LocalDate.of(2025, 12, 6), "L SANTA FE");

    assertThat(order.orderRefKey()).isEqualTo("3010091676");
    assertThat(order.orderStatusKeys()).containsExactly("2025 12 06", "06 12 2025");
    assertThat(order.storeNameKey()).isEqualTo("l santa fe");
    assertThat(order.storeNameCompactKey()).isEqualTo("lsantafe");
  }

  @Test
  void anOrderWithoutDateHasNoDateKeys() {
    SearchableOrder order =
        new SearchableOrder(ORDER, MARIA, SalesChannel.ONLINE, null, "Monterrey Centro");

    assertThat(order.orderStatusKeys()).isEmpty();
  }

  @Test
  void anItemIsSearchedByItsName() {
    SearchableItem item =
        new SearchableItem(
            "3010091676-1132351437", "1132351437", "Pantalón Levi´s", 3, "Compra en línea", ORDER);

    assertThat(item.displayNameKey()).isEqualTo("pantalon levis");
    assertThat(item.displayNameCompactKey()).isEqualTo("pantalonlevis");
  }
}
