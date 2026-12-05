package mx.com.liverpool.customerorders.order.application;

import java.util.Optional;
import java.util.function.Supplier;
import mx.com.liverpool.customerorders.order.application.port.out.SyncLock;

/** Candado de prueba: corre la tarea, salvo que se indique que otro lo tiene. */
public class FakeSyncLock implements SyncLock {

  private volatile boolean heldByAnother;

  /**
   * Indica si otra sincronización tiene el candado.
   *
   * @param held {@code true} para que las tareas no corran
   */
  public void heldByAnother(boolean held) {
    heldByAnother = held;
  }

  @Override
  public <T> Optional<T> runExclusively(Supplier<T> task) {
    if (heldByAnother) {
      return Optional.empty();
    }
    return Optional.of(task.get());
  }
}
