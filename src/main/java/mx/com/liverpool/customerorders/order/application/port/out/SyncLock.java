package mx.com.liverpool.customerorders.order.application.port.out;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Candado que evita que dos sincronizaciones se encimen, aunque corran en instancias distintas.
 */
public interface SyncLock {

  /**
   * Corre la tarea solo si nadie más tiene el candado, y lo suelta al terminar.
   *
   * @param task la tarea; si lanza una excepción, se propaga
   * @param <T> el tipo del resultado
   * @return el resultado de la tarea, o vacío si otro tenía el candado y la tarea no corrió
   */
  <T> Optional<T> runExclusively(Supplier<T> task);
}
