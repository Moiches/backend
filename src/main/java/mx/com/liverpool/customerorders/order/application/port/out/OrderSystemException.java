package mx.com.liverpool.customerorders.order.application.port.out;

/**
 * La descarga del sistema de pedidos falló o quedó incompleta.
 *
 * <p>El mensaje dice qué falló, en español y sin incluir cuerpos de respuesta.
 */
public class OrderSystemException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param message qué falló
   */
  public OrderSystemException(String message) {
    super(message);
  }

  /**
   * Crea la excepción con su causa.
   *
   * @param message qué falló
   * @param cause el error original
   */
  public OrderSystemException(String message, Throwable cause) {
    super(message, cause);
  }
}
