package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import mx.com.liverpool.customerorders.search.domain.SearchableItem;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Un artículo en la colección {@code search_items}: lo que muestra un resultado y, en
 * {@code keys}, las claves normalizadas que indexa {@code items_search}.
 *
 * <p>El {@code _id} es el código de artículo, que se repite en {@code itemId} para ordenar los
 * empates en {@code $search}, después de {@code orderRef}.
 *
 * @param id código de artículo
 * @param itemId código de artículo, indexado para ordenar
 * @param skuId SKU del producto
 * @param displayName nombre del artículo
 * @param quantity cantidad comprada
 * @param deliveryStatus estado de entrega
 * @param orderRef número del pedido al que pertenece, indexado para ordenar
 * @param keys las claves de búsqueda
 */
@Document(SearchItemDocument.COLLECTION)
record SearchItemDocument(
    @Id String id,
    String itemId,
    String skuId,
    String displayName,
    int quantity,
    String deliveryStatus,
    String orderRef,
    Keys keys) {

  static final String COLLECTION = "search_items";
  static final String ITEM_ID = "itemId";
  static final String ORDER_REF = "orderRef";
  static final String DISPLAY_NAME_KEY = "keys.displayName";
  static final String DISPLAY_NAME_COMPACT_KEY = "keys.displayNameCompact";

  static SearchItemDocument from(SearchableItem item) {
    return new SearchItemDocument(
        item.itemId(),
        item.itemId(),
        item.skuId(),
        item.displayName(),
        item.quantity(),
        item.deliveryStatus(),
        item.orderNumber().value(),
        new Keys(item.displayNameKey(), item.displayNameCompactKey()));
  }

  SearchableItem toSearchableItem() {
    return new SearchableItem(
        itemId, skuId, displayName, quantity, deliveryStatus, new OrderNumber(orderRef));
  }

  /**
   * Las claves con las que se compara la consulta.
   *
   * @param displayName nombre normalizado
   * @param displayNameCompact nombre compacto
   */
  record Keys(String displayName, String displayNameCompact) {}
}
