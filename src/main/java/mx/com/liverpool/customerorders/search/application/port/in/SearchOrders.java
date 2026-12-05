package mx.com.liverpool.customerorders.search.application.port.in;

import java.util.List;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;

/** Busca pedidos mientras se escribe. */
public interface SearchOrders {

  /**
   * Busca los pedidos que cumplen todos los parámetros de la búsqueda.
   *
   * <p>Primero salen las coincidencias exactas, luego las de prefijo y al final las aproximadas;
   * los empates se ordenan por número de pedido como texto.
   *
   * @param search la búsqueda
   * @return los pedidos, hasta el límite de la búsqueda; vacía si ninguno coincide
   */
  List<SearchableOrder> searchOrders(OrderSearch search);
}
