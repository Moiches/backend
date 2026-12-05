package mx.com.liverpool.customerorders.search.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Lo que se escribe en un parámetro de búsqueda: su largo, su normalización y sus partes. */
class SearchTermTest {

  @Test
  void normalizesWhatWasWritten() {
    SearchTerm term = SearchTerm.of("storeName", "  Santa   Fé ");

    assertThat(term.normalized()).isEqualTo("santa fe");
    assertThat(term.compact()).isEqualTo("santafe");
    assertThat(term.words()).containsExactly("santa", "fe");
  }

  @Test
  void acceptsTwoToOneHundredCharacters() {
    assertThat(SearchTerm.of("displayName", "ab").normalized()).isEqualTo("ab");
    assertThat(SearchTerm.of("displayName", "a".repeat(100)).normalized()).hasSize(100);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 101})
  void rejectsTextOutOfRange(int length) {
    String text = "a".repeat(length);

    assertThatThrownBy(() -> SearchTerm.of("displayName", text))
        .isInstanceOf(InvalidValueException.class)
        .hasMessage("Debe tener entre 2 y 100 caracteres.")
        .extracting("field")
        .isEqualTo("displayName");
  }

  @Test
  void rejectsTextWithoutLettersOrDigits() {
    assertThatThrownBy(() -> SearchTerm.of("orderRef", "--"))
        .isInstanceOf(InvalidValueException.class)
        .hasMessage("Debe tener al menos una letra o un número.")
        .extracting("field")
        .isEqualTo("orderRef");
  }

  @Test
  void rejectsMissingText() {
    assertThatThrownBy(() -> SearchTerm.of("displayName", null))
        .isInstanceOf(InvalidValueException.class)
        .hasMessage("Es obligatorio.");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "Levi´s", " levis", "santa  fe"})
  void onlyHoldsNormalizedText(String text) {
    assertThatThrownBy(() -> new SearchTerm(text)).isInstanceOf(IllegalArgumentException.class);
  }
}
