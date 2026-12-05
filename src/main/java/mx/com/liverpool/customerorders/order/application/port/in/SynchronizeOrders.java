package mx.com.liverpool.customerorders.order.application.port.in;

/** Caso de uso para sincronizar la copia local con el sistema de pedidos. */
public interface SynchronizeOrders {

  /**
   * Descarga los pedidos y los artículos del sistema de pedidos y actualiza la copia local.
   *
   * <p>Solo escribe si la descarga terminó completa: agrega lo nuevo, cambia lo que cambió y
   * borra lo que ya no existe. Al terminar publica {@code OrdersSynchronized}, cuyos oyentes
   * corren antes de que este método regrese.
   *
   * @return el resultado de la sincronización
   * @throws SyncInProgressException si ya hay otra sincronización en curso
   * @throws OrderSystemUnavailableException si el sistema de pedidos no respondió; la copia local
   *     no cambia
   */
  SyncRun synchronize();
}
