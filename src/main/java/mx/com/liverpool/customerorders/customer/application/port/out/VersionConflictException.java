package mx.com.liverpool.customerorders.customer.application.port.out;

import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/**
 * El cliente guardado ya no está en la versión con la que se leyó, o ya no existe: otro cambio
 * se guardó primero.
 */
public class VersionConflictException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param customerId el cliente que se intentó guardar
   * @param version la versión con la que se leyó
   */
  public VersionConflictException(CustomerId customerId, long version) {
    super("El cliente " + customerId + " ya no está en la versión " + version + ".");
  }
}
