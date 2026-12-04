package mx.com.liverpool.customerorders.customer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Reglas de los datos de una dirección de envío. */
class ShippingAddressTest {

  private static final UUID ID = UUID.fromString("3f1c9a52-8d4e-4b7a-9c61-2e5d7f0a8b13");

  @Test
  void losesTheSpacesAtTheEndsOfEachText() {
    ShippingAddress address =
        new ShippingAddress(
            ID,
            " Calle Durazno ",
            " 27",
            "3 ",
            " Las Águilas",
            " 01710 ",
            "Álvaro Obregón ",
            " Ciudad de México",
            "Ciudad de México ",
            " Portón negro ",
            true);

    assertThat(address)
        .extracting(
            ShippingAddress::street,
            ShippingAddress::exteriorNumber,
            ShippingAddress::interiorNumber,
            ShippingAddress::neighborhood,
            ShippingAddress::postalCode,
            ShippingAddress::municipality,
            ShippingAddress::city,
            ShippingAddress::state,
            ShippingAddress::references)
        .containsExactly(
            "Calle Durazno",
            "27",
            "3",
            "Las Águilas",
            "01710",
            "Álvaro Obregón",
            "Ciudad de México",
            "Ciudad de México",
            "Portón negro");
  }

  @Test
  void interiorNumberAndReferencesAreOptional() {
    ShippingAddress address = address("72160", null, null);

    assertThat(address.interiorNumber()).isNull();
    assertThat(address.references()).isNull();
  }

  @ParameterizedTest
  @ValueSource(strings = {"1710", "017100", "0171A", "०१७१०"})
  void postalCodeHasFiveDigits(String postalCode) {
    assertThatThrownBy(() -> address(postalCode, null, null))
        .isInstanceOfSatisfying(
            InvalidValueException.class,
            error -> assertThat(error.field()).isEqualTo("postalCode"));
  }

  @Test
  void optionalTextsCannotBeBlank() {
    assertThatThrownBy(() -> address("72160", " ", null))
        .isInstanceOfSatisfying(
            InvalidValueException.class,
            error -> assertThat(error.field()).isEqualTo("interiorNumber"));
    assertThatThrownBy(() -> address("72160", null, "a".repeat(251)))
        .isInstanceOfSatisfying(
            InvalidValueException.class,
            error -> assertThat(error.field()).isEqualTo("references"));
  }

  @Test
  void requiresAnIdentifier() {
    assertThatThrownBy(() -> address(null, "72160", null, null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void withDefaultOnlyChangesTheMark() {
    ShippingAddress address = address("72160", null, null);

    ShippingAddress marked = address.withDefault(true);

    assertThat(marked.isDefault()).isTrue();
    assertThat(marked.withDefault(false)).isEqualTo(address);
    assertThat(address.withDefault(false)).isSameAs(address);
  }

  private static ShippingAddress address(
      String postalCode, String interiorNumber, String references) {
    return address(ID, postalCode, interiorNumber, references);
  }

  private static ShippingAddress address(
      UUID addressId, String postalCode, String interiorNumber, String references) {
    return new ShippingAddress(
        addressId,
        "Avenida Juárez",
        "2925",
        interiorNumber,
        "La Paz",
        postalCode,
        "Puebla",
        "Puebla",
        "Puebla",
        references,
        false);
  }
}
