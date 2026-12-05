package mx.com.liverpool.customerorders.search.application.port.out;

import java.util.List;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import mx.com.liverpool.customerorders.search.domain.SearchableItem;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;

/**
 * La proyección de búsqueda (ADR-0014): los pedidos y artículos buscables, con sus claves
 * normalizadas, y las consultas sobre ellos.
 *
 * <p>El índice se pone al día unos instantes después de cada escritura, así que una búsqueda
 * justo después de reconstruir puede no ver todavía los cambios.
 */
public interface SearchProjection {

  /**
   * Deja la proyección igual a lo recibido: escribe lo nuevo y lo que cambió, y borra lo que ya
   * no llegó. Lo que no cambió no se escribe.
   *
   * @param orders todos los pedidos buscables, sin repetir número de pedido
   * @param items todos los artículos buscables, sin repetir código de artículo
   * @return cuántos pedidos y artículos se escribieron y borraron
   */
  ProjectionChanges replaceAll(List<SearchableOrder> orders, List<SearchableItem> items);

  /**
   * Busca pedidos, de la coincidencia más a la menos parecida.
   *
   * @param search la búsqueda
   * @return los pedidos, hasta el límite de la búsqueda
   */
  List<SearchableOrder> findOrders(OrderSearch search);

  /**
   * Busca artículos, de la coincidencia más a la menos parecida.
   *
   * @param search la búsqueda
   * @return los artículos, hasta el límite de la búsqueda
   */
  List<SearchableItem> findItems(ItemSearch search);
}
