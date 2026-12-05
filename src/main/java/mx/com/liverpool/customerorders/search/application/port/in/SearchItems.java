package mx.com.liverpool.customerorders.search.application.port.in;

import java.util.List;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.SearchableItem;

/** Busca artículos por su nombre mientras se escribe. */
public interface SearchItems {

  /**
   * Busca los artículos cuyo nombre coincide con la búsqueda.
   *
   * <p>Primero salen las coincidencias exactas, luego las de prefijo y al final las aproximadas;
   * los empates se ordenan por número de pedido como texto y, dentro de un pedido, por código de
   * artículo.
   *
   * @param search la búsqueda
   * @return los artículos, hasta el límite de la búsqueda; vacía si ninguno coincide
   */
  List<SearchableItem> searchItems(ItemSearch search);
}
