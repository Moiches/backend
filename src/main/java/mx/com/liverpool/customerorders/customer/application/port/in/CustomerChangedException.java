package mx.com.liverpool.customerorders.customer.application.port.in;

import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/**
 * El cliente no está en la versión que exigía el cambio: alguien más lo cambió desde que se
 * leyó. El API la responde como 412.
 */
public class CustomerChangedException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param customerId el cliente que cambió
   * @param version la versión que tiene ahora
   */
  public CustomerChangedException(CustomerId customerId, long version) {
    super(
        "El cliente "
            + customerId
            + " está en la versión "
            + version
            + ", que no es la que exigía el cambio.");
  }
}
