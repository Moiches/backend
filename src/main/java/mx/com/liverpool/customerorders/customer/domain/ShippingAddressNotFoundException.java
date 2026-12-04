package mx.com.liverpool.customerorders.customer.domain;

import java.util.UUID;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/** El cliente no tiene una dirección de envío con el identificador buscado. */
public class ShippingAddressNotFoundException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param customerId el cliente en el que se buscó
   * @param addressId el identificador de la dirección que se buscó
   */
  public ShippingAddressNotFoundException(CustomerId customerId, UUID addressId) {
    super("El cliente " + customerId + " no tiene la dirección de envío " + addressId + ".");
  }
}
