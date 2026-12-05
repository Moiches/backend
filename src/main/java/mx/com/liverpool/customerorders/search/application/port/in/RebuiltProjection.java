package mx.com.liverpool.customerorders.search.application.port.in;

/**
 * El resultado de reconstruir la proyección de búsqueda.
 *
 * @param orders pedidos buscables que quedaron
 * @param items artículos buscables que quedaron
 * @param written pedidos y artículos que se agregaron o cambiaron
 * @param deleted pedidos y artículos que ya no existían y se borraron
 */
public record RebuiltProjection(int orders, int items, int written, int deleted) {}
