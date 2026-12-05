package mx.com.liverpool.customerorders.search.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Los parámetros de las búsquedas de pedidos y de artículos, y su límite de resultados. */
class OrderSearchTest {

  @Test
  void normalizesEveryParameterItGets() {
    OrderSearch search = OrderSearch.of("3010-091676", "06/12", "Monterrey", null);

    assertThat(search.orderRef()).map(SearchTerm::compact).contains("3010091676");
    assertThat(search.orderStatus()).map(SearchTerm::normalized).contains("06 12");
    assertThat(search.storeName()).map(SearchTerm::normalized).contains("monterrey");
    assertThat(search.limit()).isEqualTo(new ResultLimit(ResultLimit.DEFAULT));
  }

  @Test
  void oneParameterIsEnough() {
    OrderSearch search = OrderSearch.of(null, "2025-12", null, 5);

    assertThat(search.orderRef()).isEmpty();
    assertThat(search.orderStatus()).isPresent();
    assertThat(search.storeName()).isEmpty();
    assertThat(search.limit().value()).isEqualTo(5);
  }

  @Test
  void needsAtLeastOneParameter() {
    assertThatThrownBy(() -> OrderSearch.of(null, null, null, null))
        .isInstanceOf(InvalidValueException.class)
        .hasMessage("Hace falta al menos uno de orderRef, orderStatus y storeName.")
        .extracting("field")
        .isEqualTo("orderRef");
    ResultLimit limit = ResultLimit.of(null);
    assertThatThrownBy(
            () -> new OrderSearch(Optional.empty(), Optional.empty(), Optional.empty(), limit))
        .isInstanceOf(InvalidValueException.class);
  }

  @Test
  void reportsTheInvalidParameter() {
    assertThatThrownBy(() -> OrderSearch.of(null, "//", "monterrey", null))
        .isInstanceOf(InvalidValueException.class)
        .extracting("field")
        .isEqualTo("orderStatus");
  }

  @Test
  void itemSearchNeedsTheName() {
    assertThat(ItemSearch.of("Levi´s", null).displayName().normalized()).isEqualTo("levis");
    assertThatThrownBy(() -> ItemSearch.of(null, 10))
        .isInstanceOf(InvalidValueException.class)
        .hasMessage("Es obligatorio.")
        .extracting("field")
        .isEqualTo("displayName");
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 10, 50})
  void acceptsLimitsFromOneToFifty(int limit) {
    assertThat(ResultLimit.of(limit).value()).isEqualTo(limit);
  }

  @ParameterizedTest
  @ValueSource(ints = {-1, 0, 51})
  void rejectsLimitsOutOfRange(int limit) {
    assertThatThrownBy(() -> ItemSearch.of("levis", limit))
        .isInstanceOf(InvalidValueException.class)
        .hasMessage("Debe estar entre 1 y 50.")
        .extracting("field")
        .isEqualTo("limit");
  }
}
