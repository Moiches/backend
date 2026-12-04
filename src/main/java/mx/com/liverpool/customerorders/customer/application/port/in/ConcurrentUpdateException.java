package mx.com.liverpool.customerorders.customer.application.port.in;

import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/**
 * Otros cambios simultáneos al mismo cliente ganaron todos los intentos de guardar este.
 *
 * <p>Es pasajero: repetir la solicitud un momento después normalmente funciona. El API la
 * responde como 503.
 */
public class ConcurrentUpdateException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param customerId el cliente que se intentó cambiar
   * @param attempts cuántas veces se intentó
   */
  public ConcurrentUpdateException(CustomerId customerId, int attempts) {
    super(
        "Otros cambios al cliente "
            + customerId
            + " ganaron los "
            + attempts
            + " intentos de guardar este.");
  }
}
