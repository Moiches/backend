package mx.com.liverpool.customerorders.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Paginación: la solicitud de página y la página resultante. */
class PageTest {

  @Test
  void offsetSkipsThePreviousPages() {
    assertThat(new PageRequest(0, 20).offset()).isZero();
    assertThat(new PageRequest(3, 20).offset()).isEqualTo(60);
    assertThat(new PageRequest(Integer.MAX_VALUE, 100).offset())
        .isEqualTo(Integer.MAX_VALUE * 100L);
  }

  @Test
  void pageStartsAtZero() {
    assertThatThrownBy(() -> new PageRequest(-1, 20))
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo("page"));
  }

  @ParameterizedTest
  @CsvSource({"0", "101"})
  void sizeGoesFromOneToOneHundred(int size) {
    assertThatThrownBy(() -> new PageRequest(0, size))
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo("size"));
  }

  @ParameterizedTest
  @CsvSource({"0, 0", "1, 1", "20, 1", "21, 2", "40, 2"})
  void countsThePagesOfTheWholeList(long totalElements, int totalPages) {
    Page<String> page = new Page<>(List.of(), new PageRequest(0, 20), totalElements);

    assertThat(page.totalPages()).isEqualTo(totalPages);
  }

  @Test
  void mapKeepsThePagination() {
    Page<Integer> page = new Page<>(List.of(1, 2), new PageRequest(1, 2), 5);

    Page<String> mapped = page.map(number -> "n" + number);

    assertThat(mapped.content()).containsExactly("n1", "n2");
    assertThat(mapped.request()).isEqualTo(page.request());
    assertThat(mapped.totalElements()).isEqualTo(5);
    assertThat(mapped.totalPages()).isEqualTo(3);
  }

  @Test
  void rejectsNegativeTotals() {
    PageRequest request = new PageRequest(0, 20);

    assertThatThrownBy(() -> new Page<>(List.of(), request, -1))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
