/**
 * Módulo de Búsqueda: búsqueda flexible de pedidos y artículos (ADR-0007).
 *
 * <p>Mantiene su propia proyección en {@code search_orders} y {@code search_items} (ADR-0014)
 * y la reconstruye cuando Pedidos avisa que terminó una sincronización. Los demás módulos solo
 * pueden usar sus puertos de entrada y sus eventos.
 */
package mx.com.liverpool.customerorders.search;
