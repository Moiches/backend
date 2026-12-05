package mx.com.liverpool.customerorders.order.adapter.out.shedlock;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import mx.com.liverpool.customerorders.order.application.port.out.SyncLock;
import net.javacrumbs.shedlock.core.DefaultLockingTaskExecutor;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.LockingTaskExecutor;
import net.javacrumbs.shedlock.core.LockingTaskExecutor.TaskResult;
import net.javacrumbs.shedlock.core.LockingTaskExecutor.TaskWithResult;

/**
 * El candado de la sincronización, con ShedLock: vive en MongoDB, así que solo una instancia del
 * servicio sincroniza a la vez.
 *
 * <p>El candado se suelta al terminar cada sincronización, bien o mal. Si la instancia que lo
 * tiene muere, se libera solo al pasar {@code lockAtMostFor}.
 */
public final class ShedLockSyncLock implements SyncLock {

  /** Colección de MongoDB donde viven los candados. */
  public static final String COLLECTION = "shedlock";

  /** Nombre del candado de la sincronización de pedidos. */
  public static final String LOCK_NAME = "orders-sync";

  private final LockingTaskExecutor executor;
  private final Clock clock;
  private final Duration lockAtMostFor;

  /**
   * Crea el candado.
   *
   * @param lockProvider dónde se guardan los candados
   * @param clock el reloj con el que se fecha cada candado
   * @param lockAtMostFor a qué plazo se libera solo el candado de una instancia que murió
   */
  public ShedLockSyncLock(LockProvider lockProvider, Clock clock, Duration lockAtMostFor) {
    Objects.requireNonNull(lockProvider, "lockProvider");
    this.executor = new DefaultLockingTaskExecutor(lockProvider);
    this.clock = Objects.requireNonNull(clock, "clock");
    this.lockAtMostFor = Objects.requireNonNull(lockAtMostFor, "lockAtMostFor");
  }

  @Override
  public <T> Optional<T> runExclusively(Supplier<T> task) {
    LockConfiguration configuration =
        new LockConfiguration(clock.instant(), LOCK_NAME, lockAtMostFor, Duration.ZERO);
    TaskWithResult<T> lockedTask = task::get;
    TaskResult<T> result;
    try {
      result = executor.executeWithLock(lockedTask, configuration);
    } catch (RuntimeException | Error failure) {
      throw failure;
    } catch (Throwable failure) {
      // Un Supplier no lanza excepciones verificadas, pero ShedLock declara Throwable.
      throw new IllegalStateException("Falló la tarea que corría con el candado.", failure);
    }
    return result.wasExecuted() ? Optional.of(result.getResult()) : Optional.empty();
  }
}
