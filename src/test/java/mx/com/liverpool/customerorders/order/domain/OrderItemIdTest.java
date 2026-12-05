package mx.com.liverpool.customerorders.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** El código de artículo: el número de pedido, un guion y el SKU. */
class OrderItemIdTest {

  private static final OrderNumber ORDER = new OrderNumber("3010091676");

  @Test
  void separatesTheSkuFromTheOrderNumber() {
    OrderItemId id = OrderItemId.parse(ORDER, "3010091676-1132351437");

    assertThat(id.orderNumber()).isEqualTo(ORDER);
    assertThat(id.sku()).isEqualTo(new Sku("1132351437"));
    assertThat(id.value()).isEqualTo("3010091676-1132351437");
    assertThat(id).hasToString("3010091676-1132351437");
  }

  @Test
  void acceptsSkusWithLetters() {
    OrderNumber order = new OrderNumber("20251208711700070401");

    OrderItemId id = OrderItemId.parse(order, "20251208711700070401-ci55715674037");

    assertThat(id.sku().value()).isEqualTo("ci55715674037");
  }

  @Test
  void theSkuIsWhatFollowsTheOrderNumberEvenIfItHasDashes() {
    OrderNumber order = new OrderNumber("A-1");

    assertThat(OrderItemId.parse(order, "A-1-B-2").sku()).isEqualTo(new Sku("B-2"));
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(
      strings = {
        "30100916760987-1132351437",
        "3010091676",
        "3010091676-",
        "3010091676-1132 351437",
        "632005897-749826482"
      })
  void rejectsCodesThatAreNotOfTheOrder(String itemId) {
    assertThatThrownBy(() -> OrderItemId.parse(ORDER, itemId))
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo("itemId"));
  }
}
