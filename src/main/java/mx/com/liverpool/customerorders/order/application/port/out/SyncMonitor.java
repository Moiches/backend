package mx.com.liverpool.customerorders.order.application.port.out;

import java.time.Duration;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;

/** Registra en métricas y logs cómo le fue a cada sincronización. */
public interface SyncMonitor {

  /**
   * Registra una sincronización exitosa: su duración y lo que cambió.
   *
   * @param run el resultado
   */
  void succeeded(SyncRun run);

  /**
   * Registra una sincronización que falló.
   *
   * @param elapsed cuánto tardó en fallar
   * @param reason qué falló
   */
  void failed(Duration elapsed, String reason);
}
