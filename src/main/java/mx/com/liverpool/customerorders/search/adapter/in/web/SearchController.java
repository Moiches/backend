package mx.com.liverpool.customerorders.search.adapter.in.web;

import java.util.Objects;
import mx.com.liverpool.customerorders.contract.SearchApi;
import mx.com.liverpool.customerorders.contract.model.ItemSearchResponseDto;
import mx.com.liverpool.customerorders.contract.model.OrderSearchResponseDto;
import mx.com.liverpool.customerorders.search.application.port.in.SearchItems;
import mx.com.liverpool.customerorders.search.application.port.in.SearchOrders;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * Atiende la búsqueda flexible: {@code /api/v1/orders/search} y {@code /api/v1/items/search}.
 *
 * <p>El largo de cada texto y el límite se revisan contra el contrato antes de llegar aquí; el
 * dominio los vuelve a revisar, normaliza el texto y exige al menos un parámetro en la búsqueda
 * de pedidos.
 */
@RestController
public class SearchController implements SearchApi {

  private final SearchOrders orders;
  private final SearchItems items;

  /**
   * Crea el controlador.
   *
   * @param orders la búsqueda de pedidos
   * @param items la búsqueda de artículos
   */
  public SearchController(SearchOrders orders, SearchItems items) {
    this.orders = Objects.requireNonNull(orders, "orders");
    this.items = Objects.requireNonNull(items, "items");
  }

  @Override
  public ResponseEntity<OrderSearchResponseDto> searchOrders(
      String orderRef, String orderStatus, String storeName, Integer limit) {
    OrderSearch search = OrderSearch.of(orderRef, orderStatus, storeName, limit);
    return ResponseEntity.ok(SearchWebMapper.toOrderResponse(orders.searchOrders(search)));
  }

  @Override
  public ResponseEntity<ItemSearchResponseDto> searchItems(String displayName, Integer limit) {
    ItemSearch search = ItemSearch.of(displayName, limit);
    return ResponseEntity.ok(SearchWebMapper.toItemResponse(items.searchItems(search)));
  }
}
