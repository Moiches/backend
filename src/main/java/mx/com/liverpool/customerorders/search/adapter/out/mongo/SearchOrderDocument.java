package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import java.time.LocalDate;
import java.util.List;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Un pedido en la colección {@code search_orders}: lo que muestra un resultado y, en
 * {@code keys}, las claves normalizadas que indexa {@code orders_search}.
 *
 * <p>El {@code _id} es el número de pedido, que se repite en {@code orderRef} para ordenar los
 * empates en {@code $search}. La fecha se guarda como texto ISO, igual que en {@code orders}.
 *
 * @param id número de pedido
 * @param orderRef número de pedido, indexado para ordenar
 * @param userId identificador del cliente dueño del pedido
 * @param salesChannel canal de venta
 * @param orderStatus fecha estimada de entrega en ISO, o nula si no se conoce
 * @param storeName tienda
 * @param keys las claves de búsqueda
 */
@Document(SearchOrderDocument.COLLECTION)
record SearchOrderDocument(
    @Id String id,
    String orderRef,
    String userId,
    SalesChannel salesChannel,
    String orderStatus,
    String storeName,
    Keys keys) {

  static final String COLLECTION = "search_orders";
  static final String ORDER_REF = "orderRef";
  static final String ORDER_REF_KEY = "keys.orderRef";
  static final String ORDER_STATUS_KEY = "keys.orderStatus";
  static final String STORE_NAME_KEY = "keys.storeName";
  static final String STORE_NAME_COMPACT_KEY = "keys.storeNameCompact";

  static SearchOrderDocument from(SearchableOrder order) {
    String orderRef = order.orderNumber().value();
    LocalDate date = order.estimatedDeliveryDate();
    return new SearchOrderDocument(
        orderRef,
        orderRef,
        order.customerId().value(),
        order.salesChannel(),
        date == null ? null : date.toString(),
        order.storeName(),
        new Keys(
            order.orderRefKey(),
            order.orderStatusKeys(),
            order.storeNameKey(),
            order.storeNameCompactKey()));
  }

  SearchableOrder toSearchableOrder() {
    return new SearchableOrder(
        new OrderNumber(orderRef),
        new CustomerId(userId),
        salesChannel,
        orderStatus == null ? null : LocalDate.parse(orderStatus),
        storeName);
  }

  /**
   * Las claves con las que se compara la consulta de cada parámetro.
   *
   * @param orderRef número de pedido compacto
   * @param orderStatus la fecha en ISO y en dd/mm/aaaa, normalizadas
   * @param storeName tienda normalizada
   * @param storeNameCompact tienda compacta
   */
  record Keys(
      String orderRef, List<String> orderStatus, String storeName, String storeNameCompact) {}
}
