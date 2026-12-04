package mx.com.liverpool.customerorders.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Formato del identificador de cliente y del número de pedido. */
class IdentifiersTest {

  @ParameterizedTest
  @ValueSource(
      strings = {"75c97531-abf5-4524-8107-90aa48d08efc", "12665a1b2c3d4e5f6a7b8c9d0e", "a_B-1"})
  void customerIdAcceptsTheIdentifiersOfTheOrderSystem(String value) {
    assertThat(new CustomerId(value).value()).isEqualTo(value);
    assertThat(new CustomerId(value)).hasToString(value);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"con espacio", "acentuado-é", "a/b"})
  void customerIdRejectsOtherFormats(String value) {
    assertThatThrownBy(() -> new CustomerId(value))
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo("userId"));
  }

  @Test
  void customerIdHasAtMost64Characters() {
    assertThat(new CustomerId("a".repeat(64)).value()).hasSize(64);
    assertThatThrownBy(() -> new CustomerId("a".repeat(65)))
        .isInstanceOf(InvalidValueException.class);
  }

  @Test
  void orderNumberAcceptsTheNumbersOfTheOrderSystem() {
    assertThat(new OrderNumber("20251208711600070401")).hasToString("20251208711600070401");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"3010 091676", "3010091676/1"})
  void orderNumberRejectsOtherFormats(String value) {
    assertThatThrownBy(() -> new OrderNumber(value))
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo("orderRef"));
  }
}
