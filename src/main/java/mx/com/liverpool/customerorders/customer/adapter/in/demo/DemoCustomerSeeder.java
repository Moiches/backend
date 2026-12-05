package mx.com.liverpool.customerorders.customer.adapter.in.demo;

import java.util.List;
import java.util.Objects;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageCustomers;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageShippingAddresses;
import mx.com.liverpool.customerorders.customer.application.port.in.ShippingAddressData;
import mx.com.liverpool.customerorders.customer.domain.CustomerAlreadyExistsException;
import mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

/**
 * Da de alta a los clientes de la demo que falten cuando la app termina de arrancar, para que
 * quien evalúa encuentre datos sin crearlos.
 *
 * <p>Si se vuelve a correr no duplica nada: a un cliente que ya existe no lo toca, aunque alguien
 * lo haya cambiado o borrado sus direcciones. Si la siembra falla a la mitad, la falla queda en
 * el log, la app sigue arrancada y el siguiente arranque da de alta a los que falten.
 */
public final class DemoCustomerSeeder {

  private static final Logger logger = LoggerFactory.getLogger(DemoCustomerSeeder.class);

  private final ManageCustomers customers;
  private final ManageShippingAddresses shippingAddresses;
  private final List<DemoCustomer> demoCustomers;

  /**
   * Crea el sembrador.
   *
   * @param customers el caso de uso que da de alta a los clientes
   * @param shippingAddresses el caso de uso que les agrega direcciones de envío
   * @param demoCustomers los clientes que se siembran, en orden
   */
  public DemoCustomerSeeder(
      ManageCustomers customers,
      ManageShippingAddresses shippingAddresses,
      List<DemoCustomer> demoCustomers) {
    this.customers = Objects.requireNonNull(customers, "customers");
    this.shippingAddresses = Objects.requireNonNull(shippingAddresses, "shippingAddresses");
    this.demoCustomers = List.copyOf(demoCustomers);
  }

  /** Siembra los clientes al terminar de arrancar; una falla queda en el log. */
  @EventListener(ApplicationReadyEvent.class)
  public void seedOnStartup() {
    try {
      int registered = seed();
      logger
          .atInfo()
          .addKeyValue("customersRegistered", registered)
          .log("Clientes de la demo dados de alta: {} de {}.", registered, demoCustomers.size());
    } catch (RuntimeException failure) {
      logger.error(
          "No se pudieron sembrar los clientes de la demo; el siguiente arranque lo intenta de"
              + " nuevo.",
          failure);
    }
  }

  /**
   * Da de alta a los clientes de la demo que falten, cada uno con sus direcciones de envío.
   *
   * <p>Se salta a los que ya existen y a los que tienen un correo que ya usa otro cliente.
   *
   * @return cuántos clientes dio de alta
   */
  public int seed() {
    int registered = 0;
    for (DemoCustomer demoCustomer : demoCustomers) {
      if (register(demoCustomer)) {
        registered++;
      }
    }
    return registered;
  }

  private boolean register(DemoCustomer demoCustomer) {
    try {
      customers.register(demoCustomer.customerId(), demoCustomer.data());
    } catch (CustomerAlreadyExistsException alreadyRegistered) {
      return false;
    } catch (EmailAlreadyRegisteredException emailTaken) {
      logger.warn(
          "El cliente de la demo {} no se dio de alta: otro cliente ya tiene su correo.",
          demoCustomer.customerId());
      return false;
    }
    for (ShippingAddressData address : demoCustomer.shippingAddresses()) {
      shippingAddresses.addShippingAddress(demoCustomer.customerId(), address);
    }
    return true;
  }
}
