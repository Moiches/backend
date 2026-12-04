package mx.com.liverpool.customerorders.customer.application;

import static mx.com.liverpool.customerorders.customer.CustomerFixtures.JORGE;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.MARIA;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.durazno;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.jorgeData;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.juarez;
import static mx.com.liverpool.customerorders.customer.CustomerFixtures.mariaData;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import mx.com.liverpool.customerorders.customer.application.port.in.ConcurrentUpdateException;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerChangedException;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerData;
import mx.com.liverpool.customerorders.customer.application.port.in.VersionCondition;
import mx.com.liverpool.customerorders.customer.domain.AddressLimitReachedException;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.CustomerAlreadyExistsException;
import mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException;
import mx.com.liverpool.customerorders.customer.domain.Email;
import mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddressNotFoundException;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Casos de uso de clientes y direcciones de envío, con el repositorio en memoria. */
class CustomerServiceTest {

  private final InMemoryCustomerRepository repository = new InMemoryCustomerRepository();
  private final AtomicLong addressCounter = new AtomicLong();
  private final CustomerService service =
      new CustomerService(repository, () -> new UUID(0, addressCounter.incrementAndGet()));

  @Nested
  class Registration {

    @Test
    void savesTheCustomerWithItsFirstVersion() {
      Customer registered = service.register(MARIA, mariaData());

      assertThat(registered.version()).isZero();
      assertThat(service.get(MARIA).email()).isEqualTo(mariaData().email());
    }

    @Test
    void rejectsRepeatedIdentifier() {
      service.register(MARIA, mariaData());

      assertThatThrownBy(() -> service.register(MARIA, jorgeData()))
          .isInstanceOf(CustomerAlreadyExistsException.class);
    }

    @Test
    void rejectsTheEmailOfAnotherCustomerIgnoringCase() {
      service.register(MARIA, mariaData());
      CustomerData sameEmail =
          new CustomerData("Jorge", "Ramírez", null, new Email("MARIA.Hernandez@example.com"));

      assertThatThrownBy(() -> service.register(JORGE, sameEmail))
          .isInstanceOf(EmailAlreadyRegisteredException.class);
    }
  }

  @Nested
  class Queries {

    @Test
    void failsForAnUnknownCustomer() {
      assertThatThrownBy(() -> service.get(MARIA))
          .isInstanceOf(CustomerNotFoundException.class)
          .hasMessageContaining(MARIA.value());
    }

    @Test
    void listsCustomersByIdentifierInPages() {
      service.register(MARIA, mariaData());
      service.register(JORGE, jorgeData());

      Page<Customer> first = service.list(new PageRequest(0, 1));
      Page<Customer> second = service.list(new PageRequest(1, 1));

      assertThat(first.content()).extracting(Customer::id).containsExactly(JORGE);
      assertThat(second.content()).extracting(Customer::id).containsExactly(MARIA);
      assertThat(first.totalElements()).isEqualTo(2);
      assertThat(first.totalPages()).isEqualTo(2);
    }
  }

  @Nested
  class Update {

    private final CustomerData newData =
        new CustomerData("María José", "Hernández", null, new Email("mj@example.com"));

    @Test
    void replacesTheDataAndMovesToTheNextVersion() {
      service.register(MARIA, mariaData());

      Customer updated = service.update(MARIA, newData, VersionCondition.any());

      assertThat(updated.firstName()).isEqualTo("María José");
      assertThat(updated.version()).isEqualTo(1);
      assertThat(service.get(MARIA).email()).isEqualTo(newData.email());
    }

    @Test
    void appliesWhenTheConditionHasTheCurrentVersion() {
      service.register(MARIA, mariaData());

      Customer updated = service.update(MARIA, newData, VersionCondition.oneOf(Set.of(0L)));

      assertThat(updated.version()).isEqualTo(1);
    }

    @Test
    void rejectsWhenTheCustomerChangedSinceItWasRead() {
      service.register(MARIA, mariaData());
      service.update(MARIA, mariaData(), VersionCondition.any());

      assertThatThrownBy(() -> service.update(MARIA, newData, VersionCondition.oneOf(Set.of(0L))))
          .isInstanceOf(CustomerChangedException.class);
      assertThat(service.get(MARIA).firstName()).isEqualTo("María");
    }

    @Test
    void keepsItsOwnEmailWithOtherCase() {
      service.register(MARIA, mariaData());
      CustomerData upperCase =
          new CustomerData("María", "Hernández", null, new Email("MARIA.HERNANDEZ@example.com"));

      Customer updated = service.update(MARIA, upperCase, VersionCondition.any());

      assertThat(updated.email().value()).isEqualTo("MARIA.HERNANDEZ@example.com");
    }

    @Test
    void rejectsTheEmailOfAnotherCustomer() {
      service.register(MARIA, mariaData());
      service.register(JORGE, jorgeData());
      CustomerData mariaEmail = new CustomerData("Jorge", "Ramírez", null, mariaData().email());

      assertThatThrownBy(() -> service.update(JORGE, mariaEmail, VersionCondition.any()))
          .isInstanceOf(EmailAlreadyRegisteredException.class);
    }

    @Test
    void failsForAnUnknownCustomer() {
      assertThatThrownBy(() -> service.update(MARIA, newData, VersionCondition.any()))
          .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void retriesWhenAnotherChangeIsSavedFirst() {
      service.register(MARIA, mariaData());
      repository.simulateConcurrentChanges(CustomerService.MAX_ATTEMPTS - 1);

      Customer updated = service.update(MARIA, newData, VersionCondition.any());

      assertThat(updated.firstName()).isEqualTo("María José");
      assertThat(updated.version()).isEqualTo(CustomerService.MAX_ATTEMPTS);
    }

    @Test
    void givesUpWhenEveryAttemptLosesTheRace() {
      service.register(MARIA, mariaData());
      repository.simulateConcurrentChanges(CustomerService.MAX_ATTEMPTS);

      assertThatThrownBy(() -> service.update(MARIA, newData, VersionCondition.any()))
          .isInstanceOf(ConcurrentUpdateException.class)
          .hasMessageContaining(MARIA.value());
    }

    @Test
    void losingTheRaceWithConditionMeansTheCustomerChanged() {
      service.register(MARIA, mariaData());
      repository.simulateConcurrentChanges(1);
      VersionCondition firstVersion = VersionCondition.oneOf(Set.of(0L));

      assertThatThrownBy(() -> service.update(MARIA, newData, firstVersion))
          .isInstanceOf(CustomerChangedException.class)
          .hasMessageContaining("versión 1");
    }
  }

  @Nested
  class Deletion {

    @Test
    void deletesTheCustomerForever() {
      service.register(MARIA, mariaData());

      service.delete(MARIA);

      assertThatThrownBy(() -> service.get(MARIA)).isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void failsForAnUnknownCustomer() {
      assertThatThrownBy(() -> service.delete(MARIA))
          .isInstanceOf(CustomerNotFoundException.class);
    }
  }

  @Nested
  class ShippingAddresses {

    @Test
    void addsTheAddressWithNewIdentifier() {
      service.register(MARIA, mariaData());

      ShippingAddress added = service.addShippingAddress(MARIA, durazno(false));

      assertThat(added.addressId()).isEqualTo(new UUID(0, 1));
      assertThat(added.isDefault()).isTrue();
      assertThat(service.get(MARIA).version()).isEqualTo(1);
    }

    @Test
    void answersWithTheAddressAsSaved() {
      service.register(MARIA, mariaData());
      service.addShippingAddress(MARIA, durazno(false));

      ShippingAddress second = service.addShippingAddress(MARIA, juarez(false));

      assertThat(second.isDefault()).isFalse();
      assertThat(second.interiorNumber()).isNull();
      assertThat(service.getShippingAddress(MARIA, second.addressId())).isEqualTo(second);
    }

    @Test
    void acceptsUpToTenAddresses() {
      service.register(MARIA, mariaData());
      IntStream.range(0, Customer.MAX_SHIPPING_ADDRESSES)
          .forEach(i -> service.addShippingAddress(MARIA, juarez(false)));

      assertThatThrownBy(() -> service.addShippingAddress(MARIA, durazno(false)))
          .isInstanceOf(AddressLimitReachedException.class);
      assertThat(service.listShippingAddresses(MARIA)).hasSize(Customer.MAX_SHIPPING_ADDRESSES);
    }

    @Test
    void listsTheAddressesInTheOrderTheyWereAdded() {
      service.register(MARIA, mariaData());
      ShippingAddress first = service.addShippingAddress(MARIA, durazno(false));
      ShippingAddress second = service.addShippingAddress(MARIA, juarez(true));

      assertThat(service.listShippingAddresses(MARIA))
          .extracting(ShippingAddress::addressId, ShippingAddress::isDefault)
          .containsExactly(tuple(first.addressId(), false), tuple(second.addressId(), true));
    }

    @Test
    void updatesAnAddressAndItsDefaultMark() {
      service.register(MARIA, mariaData());
      ShippingAddress first = service.addShippingAddress(MARIA, durazno(false));
      ShippingAddress second = service.addShippingAddress(MARIA, durazno(false));

      ShippingAddress updated =
          service.updateShippingAddress(MARIA, second.addressId(), juarez(true));

      assertThat(updated.street()).isEqualTo("Avenida Juárez");
      assertThat(updated.isDefault()).isTrue();
      assertThat(service.getShippingAddress(MARIA, first.addressId()).isDefault()).isFalse();
    }

    @Test
    void deletingTheDefaultAddressPromotesTheOldestRemaining() {
      service.register(MARIA, mariaData());
      ShippingAddress first = service.addShippingAddress(MARIA, durazno(false));
      ShippingAddress second = service.addShippingAddress(MARIA, juarez(false));

      service.deleteShippingAddress(MARIA, first.addressId());

      assertThat(service.listShippingAddresses(MARIA))
          .singleElement()
          .satisfies(
              address -> {
                assertThat(address.addressId()).isEqualTo(second.addressId());
                assertThat(address.isDefault()).isTrue();
              });
    }

    @Test
    void failsForAnUnknownAddress() {
      service.register(MARIA, mariaData());
      UUID unknown = UUID.randomUUID();

      assertThatThrownBy(() -> service.getShippingAddress(MARIA, unknown))
          .isInstanceOf(ShippingAddressNotFoundException.class);
      assertThatThrownBy(() -> service.updateShippingAddress(MARIA, unknown, juarez(false)))
          .isInstanceOf(ShippingAddressNotFoundException.class);
      assertThatThrownBy(() -> service.deleteShippingAddress(MARIA, unknown))
          .isInstanceOf(ShippingAddressNotFoundException.class);
    }

    @Test
    void failsForAnUnknownCustomer() {
      assertThatThrownBy(() -> service.addShippingAddress(MARIA, durazno(false)))
          .isInstanceOf(CustomerNotFoundException.class);
      assertThatThrownBy(() -> service.listShippingAddresses(MARIA))
          .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void retriesWhenAnotherChangeIsSavedFirst() {
      service.register(MARIA, mariaData());
      repository.simulateConcurrentChanges(1);

      ShippingAddress added = service.addShippingAddress(MARIA, durazno(false));

      assertThat(service.listShippingAddresses(MARIA)).containsExactly(added);
    }
  }
}
