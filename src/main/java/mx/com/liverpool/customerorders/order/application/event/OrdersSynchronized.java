package mx.com.liverpool.customerorders.order.application.event;

import java.util.Objects;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;

/**
 * Terminó una sincronización exitosa: la copia local de los pedidos ya está al día.
 *
 * <p>Clientes lo usa para recalcular {@code orders}, y Búsqueda, para reconstruir su proyección.
 * Lo hacen aunque nada haya cambiado, para corregir lo que una corrida anterior haya dejado a
 * medias.
 *
 * @param run el resultado de la sincronización
 */
public record OrdersSynchronized(SyncRun run) {

  /** Crea el evento. */
  public OrdersSynchronized {
    Objects.requireNonNull(run, "run");
  }
}
