package mx.com.liverpool.customerorders.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Los valores que describen un pedido y sus artículos. */
class ItemDetailTest {

  private static final DeliveryStatus DELIVERED = new DeliveryStatus("Pedido entregado");

  @Test
  void keepsTheNameWithItsTyposButWithSingleSpaces() {
    ItemDetail detail = new ItemDetail(1, " Zelda:  Breathe of the Wild ", DELIVERED);

    assertThat(detail.displayName()).isEqualTo("Zelda: Breathe of the Wild");
  }

  @ParameterizedTest
  @ValueSource(ints = {0, -1})
  void theQuantityIsGreaterThanZero(int quantity) {
    assertThatThrownBy(() -> new ItemDetail(quantity, "Mouse logitech", DELIVERED))
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo("quantity"));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   "})
  void theNameIsRequired(String displayName) {
    assertThatThrownBy(() -> new ItemDetail(1, displayName, DELIVERED))
        .isInstanceOfSatisfying(
            InvalidValueException.class,
            error -> assertThat(error.field()).isEqualTo("displayName"));
  }

  @Test
  void theNameHasMaximumLength() {
    String longName = "a".repeat(ItemDetail.MAX_DISPLAY_NAME_LENGTH + 1);

    assertThatThrownBy(() -> new ItemDetail(1, longName, DELIVERED))
        .isInstanceOf(InvalidValueException.class);
  }

  @Test
  void theDeliveryStatusKeepsSingleSpaces() {
    assertThat(new DeliveryStatus("Compra  en\tlínea").value()).isEqualTo("Compra en línea");
    assertThatThrownBy(() -> new DeliveryStatus(" "))
        .isInstanceOfSatisfying(
            InvalidValueException.class,
            error -> assertThat(error.field()).isEqualTo("deliveryStatus"));
  }

  @Test
  void theStoreKeepsSingleSpaces() {
    assertThat(new Store("L  SANTA FE")).hasToString("L SANTA FE");
    assertThatThrownBy(() -> new Store(null))
        .isInstanceOfSatisfying(
            InvalidValueException.class,
            error -> assertThat(error.field()).isEqualTo("storeName"));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"1132 351437", "sku/1", "ñ1"})
  void theSkuHasTheFormatOfAnIdentifier(String value) {
    assertThatThrownBy(() -> new Sku(value))
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo("skuId"));
  }

  @Test
  void theEstimatedDeliveryDateReadsAsIsoDate() {
    EstimatedDeliveryDate date = new EstimatedDeliveryDate(LocalDate.of(2025, 12, 6));

    assertThat(date).hasToString("2025-12-06");
  }
}
