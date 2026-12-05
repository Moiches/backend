package mx.com.liverpool.customerorders.search.domain;

import java.util.Objects;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;

/**
 * Un artículo de la proyección de búsqueda. Solo los artículos con detalle son buscables, porque
 * los demás no tienen nombre.
 *
 * @param itemId código de artículo: el número de pedido, un guion y el SKU
 * @param skuId SKU del producto
 * @param displayName nombre del artículo
 * @param quantity cantidad comprada
 * @param deliveryStatus estado de entrega
 * @param orderNumber pedido al que pertenece
 */
public record SearchableItem(
    String itemId,
    String skuId,
    String displayName,
    int quantity,
    String deliveryStatus,
    OrderNumber orderNumber) {

  /** Crea el artículo. */
  public SearchableItem {
    Objects.requireNonNull(itemId, "itemId");
    Objects.requireNonNull(skuId, "skuId");
    Objects.requireNonNull(displayName, "displayName");
    Objects.requireNonNull(deliveryStatus, "deliveryStatus");
    Objects.requireNonNull(orderNumber, "orderNumber");
  }

  /**
   * Devuelve el nombre normalizado, para buscar por palabra.
   *
   * @return el nombre normalizado
   */
  public String displayNameKey() {
    return SearchText.normalize(displayName);
  }

  /**
   * Devuelve el nombre en forma compacta, para buscar el nombre escrito sin espacios.
   *
   * @return el nombre normalizado y sin espacios
   */
  public String displayNameCompactKey() {
    return SearchText.compact(displayName);
  }
}
