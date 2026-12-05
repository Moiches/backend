package mx.com.liverpool.customerorders.search.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** La normalización del texto buscable, con los textos reales del sistema de pedidos. */
class SearchTextTest {

  @ParameterizedTest(name = "«{0}» queda «{1}»")
  @CsvSource(
      delimiter = '|',
      value = {
        "Pantalón Levi´s | pantalon levis",
        "Playera cabellero Levi´s | playera cabellero levis",
        "Zelda: Breathe of the Wild | zelda breathe of the wild",
        "L  SANTA FE | l santa fe",
        "Liverpool Angelópolis | liverpool angelopolis",
        "Liverpool Galerías Serdán | liverpool galerias serdan",
        "Vasos cristal 250ml | vasos cristal 250ml",
        "Celula iPhone 14 | celula iphone 14",
        "2025-12-06 | 2025 12 06",
        "06/12/2025 | 06 12 2025",
        "pantalon, | pantalon",
        "'  ¡Señor!  ' | senor"
      })
  void normalizesTheRealTexts(String text, String normalized) {
    assertThat(SearchText.normalize(text)).isEqualTo(normalized);
  }

  @ParameterizedTest(name = "«{0}»")
  @ValueSource(strings = {"Levi's", "Levi’s", "Levi‘s", "Levi´s", "Levi`s", "Leviʼs"})
  void apostrophesDoNotSplitTheWord(String text) {
    assertThat(SearchText.normalize(text)).isEqualTo("levis");
  }

  @ParameterizedTest(name = "«{0}» queda «{1}»")
  @CsvSource(
      delimiter = '|',
      value = {
        "Play Station 5 | playstation5",
        "L  SANTA FE | lsantafe",
        "3010-0916 76 | 3010091676",
        "Monterrey Centro | monterreycentro"
      })
  void compactsWithoutSpaces(String text, String compact) {
    assertThat(SearchText.compact(text)).isEqualTo(compact);
  }

  @ParameterizedTest(name = "«{0}»")
  @ValueSource(strings = {"---", "  ", "´´", "¿?"})
  void textWithoutLettersOrDigitsIsEmpty(String text) {
    assertThat(SearchText.normalize(text)).isEmpty();
    assertThat(SearchText.compact(text)).isEmpty();
  }
}
