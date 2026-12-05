package mx.com.liverpool.customerorders.order.application;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import mx.com.liverpool.customerorders.order.application.port.out.SyncMonitor;

/** Guarda lo que se registró de cada sincronización. */
public class RecordingSyncMonitor implements SyncMonitor {

  private final List<SyncRun> succeeded = new ArrayList<>();
  private final List<String> failures = new ArrayList<>();

  /**
   * Devuelve las sincronizaciones exitosas registradas.
   *
   * @return los resultados, en orden
   */
  public synchronized List<SyncRun> succeeded() {
    return List.copyOf(succeeded);
  }

  @Override
  public synchronized void succeeded(SyncRun run) {
    succeeded.add(run);
  }

  /**
   * Devuelve los motivos de las sincronizaciones fallidas registradas.
   *
   * @return los motivos, en orden
   */
  public synchronized List<String> failures() {
    return List.copyOf(failures);
  }

  @Override
  public synchronized void failed(Duration elapsed, String reason) {
    failures.add(reason);
  }
}
