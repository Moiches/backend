package mx.com.liverpool.customerorders.customer;

import java.util.UUID;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerData;
import mx.com.liverpool.customerorders.customer.application.port.in.ShippingAddressData;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.Email;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/** Datos de prueba de clientes, tomados de los ejemplos del contrato. */
public final class CustomerFixtures {

  /** Identificador real del sistema de pedidos. */
  public static final CustomerId MARIA = new CustomerId("75c97531-abf5-4524-8107-90aa48d08efc");

  /** Identificador real del sistema de pedidos que no es UUID. */
  public static final CustomerId JORGE = new CustomerId("12665a1b2c3d4e5f6a7b8c9d0e");

  private CustomerFixtures() {}

  /**
   * Datos de María Hernández.
   *
   * @return nombre, apellidos y correo
   */
  public static CustomerData mariaData() {
    return new CustomerData(
        "María", "Hernández", "López", new Email("maria.hernandez@example.com"));
  }

  /**
   * Datos de Jorge Ramírez, sin apellido materno.
   *
   * @return nombre, apellido y correo
   */
  public static CustomerData jorgeData() {
    return new CustomerData("Jorge", "Ramírez", null, new Email("jorge.ramirez@example.com"));
  }

  /**
   * María Hernández recién dada de alta, sin guardar.
   *
   * @return el cliente
   */
  public static Customer maria() {
    CustomerData data = mariaData();
    return Customer.register(
        MARIA, data.firstName(), data.paternalLastName(), data.maternalLastName(), data.email());
  }

  /**
   * Jorge Ramírez recién dado de alta, sin guardar.
   *
   * @return el cliente
   */
  public static Customer jorge() {
    CustomerData data = jorgeData();
    return Customer.register(
        JORGE, data.firstName(), data.paternalLastName(), data.maternalLastName(), data.email());
  }

  /**
   * Datos de una dirección en Las Águilas, Álvaro Obregón.
   *
   * @param isDefault si se pide como predeterminada
   * @return los datos de la dirección
   */
  public static ShippingAddressData durazno(boolean isDefault) {
    return new ShippingAddressData(
        "Calle Durazno",
        "27",
        "3",
        "Las Águilas",
        "01710",
        "Álvaro Obregón",
        "Ciudad de México",
        "Ciudad de México",
        "Portón negro junto a la papelería",
        isDefault);
  }

  /**
   * Datos de una dirección en Puebla, sin número interior ni referencias.
   *
   * @param isDefault si se pide como predeterminada
   * @return los datos de la dirección
   */
  public static ShippingAddressData juarez(boolean isDefault) {
    return new ShippingAddressData(
        "Avenida Juárez",
        "2925",
        null,
        "La Paz",
        "72160",
        "Puebla",
        "Puebla",
        "Puebla",
        null,
        isDefault);
  }

  /**
   * Una dirección con identificador nuevo.
   *
   * @param isDefault si se pide como predeterminada
   * @return la dirección
   */
  public static ShippingAddress address(boolean isDefault) {
    return durazno(isDefault).toShippingAddress(UUID.randomUUID());
  }
}
