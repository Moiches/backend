package mx.com.liverpool.customerorders.customer.domain;

/**
 * Otro cliente ya tiene ese correo; el correo es único sin distinguir mayúsculas (ADR-0004).
 *
 * <p>El mensaje no incluye el correo, porque es un dato personal y podría terminar en los logs.
 */
public class EmailAlreadyRegisteredException extends RuntimeException {

  /** Crea la excepción. */
  public EmailAlreadyRegisteredException() {
    super("Ya hay un cliente registrado con ese correo.");
  }
}
