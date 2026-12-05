package mx.com.liverpool.customerorders.order.application.port.out;

/**
 * Lo que cambió en la copia local al reemplazar los pedidos.
 *
 * @param inserted pedidos nuevos
 * @param updated pedidos que ya estaban y cambiaron
 * @param deleted pedidos que ya no llegaron y se borraron
 */
public record OrderChanges(int inserted, int updated, int deleted) {}
