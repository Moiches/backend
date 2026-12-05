package mx.com.liverpool.customerorders.order.application.port.in;

/** Ya hay una sincronización en curso, así que esta no se hizo. */
public class SyncInProgressException extends RuntimeException {

  /** Crea la excepción. */
  public SyncInProgressException() {
    super("Ya hay una sincronización de pedidos en curso.");
  }
}
