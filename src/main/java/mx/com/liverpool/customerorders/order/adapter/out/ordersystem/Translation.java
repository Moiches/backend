package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import java.util.List;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.order.domain.Order;

/**
 * Lo que dejó la traducción de una descarga.
 *
 * @param orders los pedidos válidos, sin repetir número de pedido
 * @param ordersReceived registros de pedidos que llegaron, válidos o no
 * @param dirtyData los datos sucios encontrados, en el orden en que aparecieron
 */
record Translation(List<Order> orders, int ordersReceived, List<DirtyData> dirtyData) {

  /** Crea la traducción con copias de solo lectura de sus listas. */
  Translation {
    orders = List.copyOf(orders);
    dirtyData = List.copyOf(dirtyData);
  }

  /**
   * Cuenta los registros omitidos, de pedidos o de detalles de artículos.
   *
   * @return cuántos datos sucios dejaron fuera su registro
   */
  int skipped() {
    return (int) dirtyData.stream().filter(dirty -> dirty.reason().skipsRecord()).count();
  }

  /**
   * Entrega la traducción como la espera la sincronización.
   *
   * @return los pedidos y sus cuentas
   */
  DownloadedOrders toDownloadedOrders() {
    return new DownloadedOrders(orders, ordersReceived, skipped());
  }
}
