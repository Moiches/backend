package mx.com.liverpool.customerorders.order.application.port.in;

/**
 * El sistema de pedidos no respondió o no entregó una descarga completa, así que la copia local
 * no cambió y sigue sirviendo la última versión buena.
 */
public class OrderSystemUnavailableException extends RuntimeException {

  /**
   * Crea la excepción.
   *
   * @param cause la falla del sistema de pedidos
   */
  public OrderSystemUnavailableException(Throwable cause) {
    super("El sistema de pedidos no respondió; se conserva la última copia buena.", cause);
  }
}
