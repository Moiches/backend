package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

/**
 * Por qué un registro del sistema de pedidos no llegó limpio.
 *
 * <p>Los motivos que omiten el registro lo dejan fuera de la copia y cuentan en {@code skipped};
 * los demás conservan el registro y solo corrigen o descartan el dato con problemas.
 */
enum DirtyDataReason {

  /** El pedido no trae un {@code orderRef} válido; se omite. */
  INVALID_ORDER_REF(true, "pedido sin orderRef válido"),

  /** El pedido no trae un {@code userId} válido; se omite. */
  INVALID_USER_ID(true, "pedido sin userId válido"),

  /** Otro pedido anterior ya trae el mismo {@code orderRef}; se conserva el primero. */
  DUPLICATE_ORDER(true, "pedido repetido"),

  /** El {@code canal} no es {@code online} ni {@code physical}; se omite el pedido. */
  UNKNOWN_SALES_CHANNEL(true, "canal de venta desconocido"),

  /** El pedido no trae un {@code storeName} válido; se omite. */
  INVALID_STORE(true, "pedido sin tienda válida"),

  /** El {@code orderStatus} falta o no es una fecha ISO; el pedido queda sin fecha estimada. */
  INVALID_DATE(false, "fecha estimada de entrega inválida"),

  /** Un texto trae espacios repetidos o especiales; se reducen a uno. */
  REPEATED_SPACES(false, "espacios repetidos"),

  /** Una referencia de {@code items} no es un artículo de ese pedido; se descarta. */
  INVALID_ITEM_REFERENCE(false, "referencia a un artículo inválida"),

  /** El pedido menciona dos veces el mismo artículo; se conserva una. */
  DUPLICATE_ITEM_REFERENCE(false, "artículo repetido en el pedido"),

  /** El pedido menciona un artículo que el sistema de pedidos no describe. */
  ITEM_WITHOUT_DETAIL(false, "artículo sin detalle"),

  /** El detalle de un artículo no trae un {@code itemId} o un dato válido; se omite. */
  INVALID_ITEM_DETAIL(true, "detalle de artículo inválido"),

  /** Otro detalle anterior ya describe el mismo artículo; se conserva el primero. */
  DUPLICATE_ITEM_DETAIL(true, "detalle de artículo repetido"),

  /** El {@code skuId} del detalle no es el del {@code itemId}; manda el del {@code itemId}. */
  SKU_MISMATCH(false, "skuId distinto al del itemId"),

  /** Hay detalle de un artículo que ningún pedido menciona. */
  UNUSED_ITEM_DETAIL(false, "detalle de un artículo que ningún pedido menciona");

  private final boolean skipsRecord;
  private final String description;

  DirtyDataReason(boolean skipsRecord, String description) {
    this.skipsRecord = skipsRecord;
    this.description = description;
  }

  /**
   * Dice si el motivo deja fuera el registro completo.
   *
   * @return {@code true} si el registro se omite
   */
  boolean skipsRecord() {
    return skipsRecord;
  }

  /**
   * Describe el motivo para el log.
   *
   * @return la descripción, en español
   */
  String description() {
    return description;
  }
}
