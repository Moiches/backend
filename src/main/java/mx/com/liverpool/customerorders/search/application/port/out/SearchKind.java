package mx.com.liverpool.customerorders.search.application.port.out;

/** Qué se busca: pedidos o artículos. Separa las métricas de cada búsqueda. */
public enum SearchKind {

  /** Búsqueda de pedidos. */
  ORDERS,

  /** Búsqueda de artículos. */
  ITEMS
}
