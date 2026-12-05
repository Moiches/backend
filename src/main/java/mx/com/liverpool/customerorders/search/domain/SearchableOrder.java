package mx.com.liverpool.customerorders.search.domain;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;

/**
 * Un pedido de la proyección de búsqueda: lo que muestra un resultado y las claves con las que
 * se compara la consulta.
 *
 * @param orderNumber número de pedido
 * @param customerId cliente dueño del pedido
 * @param salesChannel canal de venta
 * @param estimatedDeliveryDate fecha estimada de entrega, o {@code null} si no se conoce
 * @param storeName tienda
 */
public record SearchableOrder(
    OrderNumber orderNumber,
    CustomerId customerId,
    SalesChannel salesChannel,
    LocalDate estimatedDeliveryDate,
    String storeName) {

  private static final DateTimeFormatter DAY_MONTH_YEAR =
      DateTimeFormatter.ofPattern("dd/MM/uuuu");

  /** Crea el pedido. */
  public SearchableOrder {
    Objects.requireNonNull(orderNumber, "orderNumber");
    Objects.requireNonNull(customerId, "customerId");
    Objects.requireNonNull(salesChannel, "salesChannel");
    Objects.requireNonNull(storeName, "storeName");
  }

  /**
   * Devuelve el número de pedido en forma compacta, el que se compara con {@code orderRef}.
   *
   * @return el número normalizado y sin espacios
   */
  public String orderRefKey() {
    return SearchText.compact(orderNumber.value());
  }

  /**
   * Devuelve la fecha estimada de entrega en los dos formatos que se pueden escribir, ISO y
   * dd/mm/aaaa, normalizados: {@code 2025-12-06} queda {@code "2025 12 06"} y
   * {@code "06 12 2025"}.
   *
   * @return las dos formas de la fecha; vacía si no se conoce
   */
  public List<String> orderStatusKeys() {
    if (estimatedDeliveryDate == null) {
      return List.of();
    }
    return List.of(
        SearchText.normalize(estimatedDeliveryDate.toString()),
        SearchText.normalize(DAY_MONTH_YEAR.format(estimatedDeliveryDate)));
  }

  /**
   * Devuelve la tienda normalizada, para buscar por palabra.
   *
   * @return la tienda normalizada
   */
  public String storeNameKey() {
    return SearchText.normalize(storeName);
  }

  /**
   * Devuelve la tienda en forma compacta, para buscar el nombre escrito sin espacios.
   *
   * @return la tienda normalizada y sin espacios
   */
  public String storeNameCompactKey() {
    return SearchText.compact(storeName);
  }
}
