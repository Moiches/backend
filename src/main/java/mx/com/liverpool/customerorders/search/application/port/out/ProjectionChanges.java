package mx.com.liverpool.customerorders.search.application.port.out;

/**
 * Lo que cambió en la proyección de búsqueda al reemplazarla.
 *
 * @param written pedidos y artículos que se agregaron o cambiaron
 * @param deleted pedidos y artículos que ya no llegaron y se borraron
 */
public record ProjectionChanges(int written, int deleted) {}
