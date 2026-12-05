package mx.com.liverpool.customerorders.order.application.port.out;

/**
 * Sistema de pedidos: el sistema externo dueño de los pedidos y sus artículos.
 *
 * <p>Sus adaptadores pasan lo que reciben por la capa anticorrupción, así que el núcleo solo ve
 * pedidos válidos del dominio.
 */
public interface OrderSystem {

  /**
   * Descarga todos los pedidos con sus artículos.
   *
   * @return los pedidos válidos, cuántos llegaron y cuántos registros se omitieron
   * @throws OrderSystemException si la descarga no terminó completa
   */
  DownloadedOrders download();
}
