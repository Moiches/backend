package mx.com.liverpool.customerorders.customer.domain;

import static mx.com.liverpool.customerorders.customer.CustomerFixtures.MARIA;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.address;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.maria;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Reglas del cliente y de sus direcciones de envío. */
class CustomerTest {

  private static final Email EMAIL = new Email("maria.hernandez@example.com");

  @Nested
  class Registration {

    @Test
    void startsWithoutAddressesOrdersOrSavedVersion() {
      Customer customer = maria();

      assertThat(customer.id()).isEqualTo(MARIA);
      assertThat(customer.firstName()).isEqualTo("María");
      assertThat(customer.paternalLastName()).isEqualTo("Hernández");
      assertThat(customer.maternalLastName()).isEqualTo("López");
      assertThat(customer.email()).isEqualTo(EMAIL);
      assertThat(customer.shippingAddresses()).isEmpty();
      assertThat(customer.orders()).isEmpty();
      assertThat(customer.version()).isEqualTo(Customer.INITIAL_VERSION);
    }

    @Test
    void namesLoseTheSpacesAtTheEnds() {
      Customer customer = Customer.register(MARIA, " María ", " Hernández", "López ", EMAIL);

      assertThat(customer.firstName()).isEqualTo("María");
      assertThat(customer.paternalLastName()).isEqualTo("Hernández");
      assertThat(customer.maternalLastName()).isEqualTo("López");
    }

    @Test
    void maternalLastNameIsOptional() {
      Customer customer = Customer.register(MARIA, "Jorge", "Ramírez", null, EMAIL);

      assertThat(customer.maternalLastName()).isNull();
    }

    @Test
    void namesAreRequiredAndHaveAtMost100Characters() {
      assertInvalid(() -> Customer.register(MARIA, " ", "Hernández", null, EMAIL), "firstName");
      assertInvalid(
          () -> Customer.register(MARIA, "María", "a".repeat(101), null, EMAIL),
          "paternalLastName");
      assertInvalid(
          () -> Customer.register(MARIA, "María", "Hernández", "", EMAIL), "maternalLastName");
    }
  }

  @Nested
  class DataChange {

    @Test
    void replacesTheNamesAndTheEmail() {
      Customer customer = maria();
      Email email = new Email("maria.hernandez.lopez@example.com");

      customer.changeData("María José", "Hernández", null, email);

      assertThat(customer.firstName()).isEqualTo("María José");
      assertThat(customer.maternalLastName()).isNull();
      assertThat(customer.email()).isEqualTo(email);
    }

    @Test
    void changesNothingIfSomeDataIsInvalid() {
      Customer customer = maria();
      Email email = new Email("otro@example.com");

      assertInvalid(() -> customer.changeData("Ana", "Pérez", " ", email), "maternalLastName");

      assertThat(customer.firstName()).isEqualTo("María");
      assertThat(customer.email()).isEqualTo(EMAIL);
    }
  }

  @Nested
  class ShippingAddresses {

    @Test
    void theFirstAddressBecomesTheDefaultOne() {
      Customer customer = maria();

      ShippingAddress added = customer.addShippingAddress(address(false));

      assertThat(added.isDefault()).isTrue();
      assertThat(customer.shippingAddresses()).containsExactly(added);
    }

    @Test
    void otherAddressesBecomeDefaultOnlyWhenAsked() {
      Customer customer = maria();
      ShippingAddress first = customer.addShippingAddress(address(false));

      ShippingAddress second = customer.addShippingAddress(address(false));

      assertThat(second.isDefault()).isFalse();
      assertThat(defaultAddress(customer)).isEqualTo(first.addressId());

      ShippingAddress third = customer.addShippingAddress(address(true));

      assertThat(third.isDefault()).isTrue();
      assertThat(defaultAddress(customer)).isEqualTo(third.addressId());
      assertThat(customer.shippingAddresses())
          .extracting(ShippingAddress::addressId)
          .containsExactly(first.addressId(), second.addressId(), third.addressId());
    }

    @Test
    void acceptsUpToTenAddresses() {
      Customer customer = maria();
      IntStream.range(0, Customer.MAX_SHIPPING_ADDRESSES)
          .forEach(i -> customer.addShippingAddress(address(false)));

      assertThatThrownBy(() -> customer.addShippingAddress(address(true)))
          .isInstanceOf(AddressLimitReachedException.class)
          .hasMessageContaining(MARIA.value());
      assertThat(customer.shippingAddresses()).hasSize(Customer.MAX_SHIPPING_ADDRESSES);
    }

    @Test
    void doesNotRepeatAnAddressIdentifier() {
      Customer customer = maria();
      ShippingAddress address = customer.addShippingAddress(address(false));

      assertThatThrownBy(() -> customer.addShippingAddress(address))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void replacingKeepsThePositionOfTheAddress() {
      Customer customer = maria();
      ShippingAddress first = customer.addShippingAddress(address(false));
      ShippingAddress second = customer.addShippingAddress(address(false));
      ShippingAddress changed = withPostalCode(first, "72160");

      ShippingAddress replaced = customer.replaceShippingAddress(changed);

      assertThat(replaced.postalCode()).isEqualTo("72160");
      assertThat(customer.shippingAddresses())
          .extracting(ShippingAddress::addressId)
          .containsExactly(first.addressId(), second.addressId());
    }

    @Test
    void replacingWithFalseDoesNotRemoveTheDefaultMark() {
      Customer customer = maria();
      ShippingAddress first = customer.addShippingAddress(address(false));
      customer.addShippingAddress(address(false));

      ShippingAddress replaced = customer.replaceShippingAddress(first.withDefault(false));

      assertThat(replaced.isDefault()).isTrue();
      assertThat(defaultAddress(customer)).isEqualTo(first.addressId());
    }

    @Test
    void replacingWithTrueMovesTheDefaultMark() {
      Customer customer = maria();
      customer.addShippingAddress(address(false));
      ShippingAddress second = customer.addShippingAddress(address(false));

      ShippingAddress replaced = customer.replaceShippingAddress(second.withDefault(true));

      assertThat(replaced.isDefault()).isTrue();
      assertThat(defaultAddress(customer)).isEqualTo(second.addressId());
    }

    @Test
    void replacingAnUnknownAddressFails() {
      Customer customer = maria();

      assertThatThrownBy(() -> customer.replaceShippingAddress(address(false)))
          .isInstanceOf(ShippingAddressNotFoundException.class);
    }

    @Test
    void removingTheDefaultPromotesTheOldestRemaining() {
      Customer customer = maria();
      ShippingAddress oldest = customer.addShippingAddress(address(false));
      customer.addShippingAddress(address(false));
      ShippingAddress chosen = customer.addShippingAddress(address(true));

      customer.removeShippingAddress(chosen.addressId());

      assertThat(defaultAddress(customer)).isEqualTo(oldest.addressId());
    }

    @Test
    void removingAnotherAddressKeepsTheDefault() {
      Customer customer = maria();
      ShippingAddress first = customer.addShippingAddress(address(false));
      ShippingAddress second = customer.addShippingAddress(address(false));

      customer.removeShippingAddress(second.addressId());

      assertThat(customer.shippingAddresses()).containsExactly(first);
    }

    @Test
    void removingTheLastAddressLeavesNone() {
      Customer customer = maria();
      ShippingAddress only = customer.addShippingAddress(address(false));

      customer.removeShippingAddress(only.addressId());

      assertThat(customer.shippingAddresses()).isEmpty();
    }

    @Test
    void findsAnAddressByItsIdentifier() {
      Customer customer = maria();
      ShippingAddress added = customer.addShippingAddress(address(false));
      UUID unknown = UUID.randomUUID();

      assertThat(customer.shippingAddress(added.addressId())).isEqualTo(added);
      assertThatThrownBy(() -> customer.shippingAddress(unknown))
          .isInstanceOf(ShippingAddressNotFoundException.class)
          .hasMessageContaining(unknown.toString());
      assertThatThrownBy(() -> customer.removeShippingAddress(unknown))
          .isInstanceOf(ShippingAddressNotFoundException.class);
    }

    @Test
    void theListOfAddressesIsReadOnly() {
      Customer customer = maria();
      List<ShippingAddress> addresses = customer.shippingAddresses();
      ShippingAddress address = address(false);

      assertThatThrownBy(() -> addresses.add(address))
          .isInstanceOf(UnsupportedOperationException.class);
    }
  }

  @Nested
  class Orders {

    @Test
    void replacesItsOrdersWithItsOwnCopy() {
      Customer customer = maria();
      List<OrderNumber> orders = new ArrayList<>(List.of(new OrderNumber("3010091676")));

      customer.replaceOrders(orders);
      orders.add(new OrderNumber("632005897"));

      assertThat(customer.orders()).containsExactly(new OrderNumber("3010091676"));
      assertThat(customer.version()).isEqualTo(Customer.INITIAL_VERSION);
    }

    @Test
    void canBeLeftWithoutOrders() {
      Customer customer =
          Customer.restore(
              MARIA,
              "María",
              "Hernández",
              null,
              EMAIL,
              List.of(),
              List.of(new OrderNumber("3010091676")),
              2);

      customer.replaceOrders(List.of());

      assertThat(customer.orders()).isEmpty();
    }
  }

  @Nested
  class Restoration {

    @Test
    void keepsTheSavedState() {
      ShippingAddress address = address(true);
      List<OrderNumber> orders = List.of(new OrderNumber("3010091676"));

      Customer customer =
          Customer.restore(
              MARIA, "María", "Hernández", null, EMAIL, List.of(address), orders, 3);

      assertThat(customer.shippingAddresses()).containsExactly(address);
      assertThat(customer.orders()).isEqualTo(orders);
      assertThat(customer.version()).isEqualTo(3);
    }

    @Test
    void rejectsAddressesThatBreakTheRules() {
      ShippingAddress first = address(true);
      ShippingAddress second = address(true);

      assertCannotRestore(List.of(first, second));
      assertCannotRestore(List.of(first.withDefault(false)));
      assertCannotRestore(List.of(first, first.withDefault(false)));
      assertCannotRestore(
          IntStream.rangeClosed(0, Customer.MAX_SHIPPING_ADDRESSES)
              .mapToObj(i -> address(i == 0))
              .toList());
    }

    @Test
    void rejectsNegativeVersions() {
      assertThatThrownBy(() -> restore(List.of(), -1)).isInstanceOf(IllegalArgumentException.class);
    }

    private void assertCannotRestore(List<ShippingAddress> addresses) {
      assertThatThrownBy(() -> restore(addresses, 1)).isInstanceOf(IllegalArgumentException.class);
    }

    private Customer restore(List<ShippingAddress> addresses, long version) {
      return Customer.restore(
          MARIA, "María", "Hernández", null, EMAIL, addresses, List.of(), version);
    }
  }

  private static UUID defaultAddress(Customer customer) {
    List<UUID> defaults =
        customer.shippingAddresses().stream()
            .filter(ShippingAddress::isDefault)
            .map(ShippingAddress::addressId)
            .toList();
    assertThat(defaults).hasSize(1);
    return defaults.get(0);
  }

  private static ShippingAddress withPostalCode(ShippingAddress address, String postalCode) {
    return new ShippingAddress(
        address.addressId(),
        address.street(),
        address.exteriorNumber(),
        address.interiorNumber(),
        address.neighborhood(),
        postalCode,
        address.municipality(),
        address.city(),
        address.state(),
        address.references(),
        address.isDefault());
  }

  private static void assertInvalid(ThrowingCallable call, String field) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            InvalidValueException.class, error -> assertThat(error.field()).isEqualTo(field));
  }
}
