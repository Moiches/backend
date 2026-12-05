package mx.com.liverpool.customerorders.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Reglas comunes de los textos que llegan al dominio. */
class TextsTest {

  @Test
  void requiredTextLosesTheSpacesAtTheEnds() {
    assertThat(Texts.required("city", "  Ciudad de México \t", 100)).isEqualTo("Ciudad de México");
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "   ", "\t\n"})
  void requiredTextCannotBeMissingOrBlank(String value) {
    assertThatThrownBy(() -> Texts.required("city", value, 100))
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo("city"));
  }

  @Test
  void requiredTextHasMaximumLengthWithoutEndSpaces() {
    assertThat(Texts.required("city", " " + "a".repeat(5) + " ", 5)).hasSize(5);
    assertThatThrownBy(() -> Texts.required("city", "a".repeat(6), 5))
        .isInstanceOf(InvalidValueException.class)
        .hasMessage("Debe tener como máximo 5 caracteres.");
  }

  @Test
  void singleSpacedTextHasOneSpaceBetweenWords() {
    assertThat(Texts.requiredSingleSpaced("storeName", " L  SANTA\tFE ", 100))
        .isEqualTo("L SANTA FE");
    assertThat(Texts.requiredSingleSpaced("storeName", "L\u00A0\u00A0SANTA FE", 100)) // NBSP
        .isEqualTo("L SANTA FE");
  }

  @Test
  void singleSpacedTextIsStillRequired() {
    assertThatThrownBy(() -> Texts.requiredSingleSpaced("storeName", null, 100))
        .isInstanceOf(InvalidValueException.class)
        .hasMessage("Es obligatorio.");
  }

  @Test
  void collapsingSpacesKeepsTheEnds() {
    assertThat(Texts.collapseSpaces("  a  b  ")).isEqualTo(" a b ");
  }

  @Test
  void optionalTextCanBeMissingButNotBlank() {
    assertThat(Texts.optional("references", null, 250)).isNull();
    assertThat(Texts.optional("references", " Portón negro ", 250)).isEqualTo("Portón negro");
    assertThatThrownBy(() -> Texts.optional("references", " ", 250))
        .isInstanceOf(InvalidValueException.class);
  }
}
