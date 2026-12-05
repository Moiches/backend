package mx.com.liverpool.customerorders.shared.domain;

/**
 * Canal de venta: medio por el que se hizo un pedido.
 *
 * <p>Vive en shared porque, además de Pedidos, Clientes lo muestra al listar los pedidos de un
 * cliente. En el JSON se llama {@code salesChannel} (ADR-0005).
 */
public enum SalesChannel {

  /** En línea: la app o el sitio web. En el JSON, {@code online}. */
  ONLINE,

  /** En una tienda física. En el JSON, {@code physical}. */
  PHYSICAL_STORE
}
