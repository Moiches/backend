package mx.com.liverpool.customerorders.order.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import mx.com.liverpool.customerorders.order.application.port.out.SyncRunRepository;

/** Resultados de las sincronizaciones en memoria. */
public class InMemorySyncRunRepository implements SyncRunRepository {

  private final List<SyncRun> succeeded = new ArrayList<>();
  private final List<String> failures = new ArrayList<>();
  private RuntimeException saveFailure;

  /**
   * Hace que guardar una falla falle también, como si la base no respondiera.
   *
   * @param failure el error que lanzará
   */
  public synchronized void failSavingFailures(RuntimeException failure) {
    saveFailure = failure;
  }

  /**
   * Devuelve los motivos de las sincronizaciones que fallaron, en orden.
   *
   * @return los motivos
   */
  public synchronized List<String> failures() {
    return List.copyOf(failures);
  }

  @Override
  public synchronized void saveSucceeded(SyncRun run) {
    succeeded.add(run);
  }

  @Override
  public synchronized void saveFailed(Instant startedAt, Instant finishedAt, String reason) {
    if (saveFailure != null) {
      throw saveFailure;
    }
    failures.add(reason);
  }

  @Override
  public synchronized Optional<SyncRun> findLastSucceeded() {
    return succeeded.stream().max(Comparator.comparing(SyncRun::finishedAt));
  }
}
