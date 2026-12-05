package mx.com.liverpool.customerorders.order;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.domain.DeliveryStatus;
import mx.com.liverpool.customerorders.order.domain.EstimatedDeliveryDate;
import mx.com.liverpool.customerorders.order.domain.ItemDetail;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.order.domain.OrderItem;
import mx.com.liverpool.customerorders.order.domain.OrderItemId;
import mx.com.liverpool.customerorders.order.domain.Store;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;

/** Pedidos de prueba, tomados de los datos reales del sistema de pedidos. */
public final class OrderFixtures {

  /** Cliente real con tres pedidos. */
  public static final CustomerId MARIA = new CustomerId("75c97531-abf5-4524-8107-90aa48d08efc");

  /** Cliente real con un pedido en tienda física. */
  public static final CustomerId TOLUCA_CUSTOMER =
      new CustomerId("aa2ae8bf-6b32-45dc-bb69-14e899bd8fed");

  /** Pedido de María con el detalle de sus dos artículos. */
  public static final OrderNumber WITH_DETAIL = new OrderNumber("3010091676");

  /** Pedido de María cuyos dos artículos no tienen detalle. */
  public static final OrderNumber WITHOUT_DETAIL = new OrderNumber("30100916760987");

  /** Pedido de María con un solo artículo, sin detalle. */
  public static final OrderNumber SINGLE_ITEM = new OrderNumber("632005897");

  /** Pedido en tienda física de otro cliente. */
  public static final OrderNumber PHYSICAL_STORE = new OrderNumber("20251216366900020031");

  /** Cliente real cuyo identificador no es UUID. */
  public static final CustomerId NON_UUID_CUSTOMER = new CustomerId("12665a1b2c3d4e5f6a7b8c9d0e");

  /** Pedido del cliente cuyo identificador no es UUID. */
  public static final OrderNumber NON_UUID_CUSTOMER_ORDER = new OrderNumber("301009163489");

  private OrderFixtures() {}

  /**
   * El pedido 3010091676: en línea, en L SANTA FE, con el detalle de sus dos artículos.
   *
   * @return el pedido
   */
  public static Order withDetail() {
    return new Order(
        WITH_DETAIL,
        MARIA,
        SalesChannel.ONLINE,
        date("2025-12-06"),
        new Store("L  SANTA FE"),
        List.of(
            described(WITH_DETAIL, "1132351437", 3, "Pantalón Levi´s", "Compra en línea"),
            described(WITH_DETAIL, "1179743767", 4, "Vasos cristal 250ml", "Compra en tienda")));
  }

  /**
   * El pedido 30100916760987: los mismos artículos que 3010091676, pero sin detalle.
   *
   * @return el pedido
   */
  public static Order withoutDetail() {
    return new Order(
        WITHOUT_DETAIL,
        MARIA,
        SalesChannel.ONLINE,
        date("2025-12-06"),
        new Store("L  SANTA FE"),
        List.of(
            undescribed(WITHOUT_DETAIL, "1132351437"), undescribed(WITHOUT_DETAIL, "1179743767")));
  }

  /**
   * El pedido 632005897: un solo artículo, sin detalle.
   *
   * @return el pedido
   */
  public static Order singleItem() {
    return new Order(
        SINGLE_ITEM,
        MARIA,
        SalesChannel.ONLINE,
        date("2026-05-15"),
        new Store("Monterrey Centro"),
        List.of(undescribed(SINGLE_ITEM, "749826482")));
  }

  /**
   * El pedido 20251216366900020031: en tienda física, de otro cliente.
   *
   * @return el pedido
   */
  public static Order physicalStore() {
    return new Order(
        PHYSICAL_STORE,
        TOLUCA_CUSTOMER,
        SalesChannel.PHYSICAL_STORE,
        date("2025-12-08"),
        new Store("Liverpool Galerías Toluca"),
        List.of(
            described(PHYSICAL_STORE, "1171500610", 2, "Control Xbox one", "Pedido entregado"),
            described(PHYSICAL_STORE, "898", 1, "Play Station 5", "Pedido entregado")));
  }

  /**
   * El pedido 301009163489, del cliente cuyo identificador no es UUID.
   *
   * @return el pedido
   */
  public static Order ofNonUuidCustomer() {
    return new Order(
        NON_UUID_CUSTOMER_ORDER,
        NON_UUID_CUSTOMER,
        SalesChannel.ONLINE,
        date("2025-12-06"),
        new Store("Monterrey Centro"),
        List.of(
            described(
                NON_UUID_CUSTOMER_ORDER, "5434323412", 1, "Celula iPhone 14", "Compra en línea")));
  }

  /**
   * Un artículo con detalle.
   *
   * @param orderNumber el pedido del artículo
   * @param sku el SKU
   * @param quantity la cantidad
   * @param displayName el nombre
   * @param deliveryStatus el estado de entrega
   * @return el artículo
   */
  public static OrderItem described(
      OrderNumber orderNumber,
      String sku,
      int quantity,
      String displayName,
      String deliveryStatus) {
    return OrderItem.withDetail(
        itemId(orderNumber, sku),
        new ItemDetail(quantity, displayName, new DeliveryStatus(deliveryStatus)));
  }

  /**
   * Un artículo sin detalle.
   *
   * @param orderNumber el pedido del artículo
   * @param sku el SKU
   * @return el artículo
   */
  public static OrderItem undescribed(OrderNumber orderNumber, String sku) {
    return OrderItem.withoutDetail(itemId(orderNumber, sku));
  }

  private static OrderItemId itemId(OrderNumber orderNumber, String sku) {
    return OrderItemId.parse(orderNumber, orderNumber.value() + "-" + sku);
  }

  private static Optional<EstimatedDeliveryDate> date(String isoDate) {
    return Optional.of(new EstimatedDeliveryDate(LocalDate.parse(isoDate)));
  }
}
