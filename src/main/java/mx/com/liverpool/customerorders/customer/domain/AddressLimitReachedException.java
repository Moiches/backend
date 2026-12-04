package mx.com.liverpool.customerorders.customer.domain;

import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/** El cliente ya tiene el máximo de direcciones de envío y no admite otra. */
public class AddressLimitReachedException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param customerId el cliente que ya llegó al máximo
   */
  public AddressLimitReachedException(CustomerId customerId) {
    super(
        "El cliente "
            + customerId
            + " ya tiene "
            + Customer.MAX_SHIPPING_ADDRESSES
            + " direcciones de envío.");
  }
}
