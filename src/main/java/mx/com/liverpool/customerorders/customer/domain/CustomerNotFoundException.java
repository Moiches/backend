package mx.com.liverpool.customerorders.customer.domain;

import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/** No existe un cliente con el identificador buscado. */
public class CustomerNotFoundException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param customerId el identificador que se buscó
   */
  public CustomerNotFoundException(CustomerId customerId) {
    super("No existe un cliente con el identificador " + customerId + ".");
  }
}
