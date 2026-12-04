package mx.com.liverpool.customerorders.customer.domain;

import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/** Ya existe un cliente con ese identificador; el identificador es único (ADR-0004). */
public class CustomerAlreadyExistsException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param customerId el identificador repetido
   */
  public CustomerAlreadyExistsException(CustomerId customerId) {
    super("Ya existe un cliente con el identificador " + customerId + ".");
  }
}
