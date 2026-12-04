/**
 * Módulo de Pedidos: la copia de solo lectura de los pedidos del sistema de pedidos (ADR-0001).
 *
 * <p>Sincroniza la copia y es dueño de las colecciones {@code orders}, {@code sync_runs} y
 * {@code shedlock}. Al terminar cada sincronización publica un evento. Los demás módulos solo
 * pueden usar sus puertos de entrada y sus eventos.
 */
package mx.com.liverpool.customerorders.order;
