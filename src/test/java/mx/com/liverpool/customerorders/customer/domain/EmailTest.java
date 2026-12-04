package mx.com.liverpool.customerorders.customer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Correo de un cliente: formato y llave para la unicidad. */
class EmailTest {

  @Test
  void keepsItsCaseButItsKeyIgnoresIt() {
    Email email = new Email("  Maria.Hernandez@Example.com ");

    assertThat(email.value()).isEqualTo("Maria.Hernandez@Example.com");
    assertThat(email).hasToString("Maria.Hernandez@Example.com");
    assertThat(email.key()).isEqualTo("maria.hernandez@example.com");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {"maria", "@example.com", "maria@", "maria hernandez@example.com", "maria@ex .com"})
  void rejectsWhatIsNotAnEmailAddress(String value) {
    assertThatThrownBy(() -> new Email(value))
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo("email"));
  }

  @Test
  void hasAtMost254Characters() {
    String domain = "@example.com";
    String longest = "a".repeat(Email.MAX_LENGTH - domain.length()) + domain;

    assertThat(new Email(longest).value()).hasSize(Email.MAX_LENGTH);
    assertThatThrownBy(() -> new Email("a" + longest)).isInstanceOf(InvalidValueException.class);
  }
}
