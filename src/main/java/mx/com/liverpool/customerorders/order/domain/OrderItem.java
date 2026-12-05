package mx.com.liverpool.customerorders.order.domain;

import java.util.Objects;
import java.util.Optional;

/**
 * Artículo: un producto dentro de un pedido.
 *
 * <p>Si el sistema de pedidos no describe al artículo que el pedido menciona, es un artículo sin
 * detalle: {@link #detail()} queda vacío y solo se conocen su código y su SKU (ADR-0005).
 *
 * @param id el código del artículo
 * @param detail el detalle, o vacío si el sistema de pedidos no lo tiene
 */
public record OrderItem(OrderItemId id, Optional<ItemDetail> detail) {

  /** Crea el artículo. */
  public OrderItem {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(detail, "detail");
  }

  /**
   * Crea un artículo con su detalle.
   *
   * @param id el código del artículo
   * @param detail lo que el sistema de pedidos informa del artículo
   * @return el artículo
   */
  public static OrderItem withDetail(OrderItemId id, ItemDetail detail) {
    return new OrderItem(id, Optional.of(detail));
  }

  /**
   * Crea un artículo sin detalle.
   *
   * @param id el código del artículo
   * @return el artículo, con el detalle vacío
   */
  public static OrderItem withoutDetail(OrderItemId id) {
    return new OrderItem(id, Optional.empty());
  }

  /**
   * Devuelve el SKU del artículo, que se conoce aunque no tenga detalle.
   *
   * @return el SKU que forma parte del código de artículo
   */
  public Sku sku() {
    return id.sku();
  }
}
