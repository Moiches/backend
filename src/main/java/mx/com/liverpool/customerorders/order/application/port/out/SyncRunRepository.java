package mx.com.liverpool.customerorders.order.application.port.out;

import java.time.Instant;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;

/** Dónde queda el resultado de cada sincronización, exitosa o fallida. */
public interface SyncRunRepository {

  /**
   * Guarda una sincronización exitosa.
   *
   * @param run el resultado
   */
  void saveSucceeded(SyncRun run);

  /**
   * Guarda una sincronización que falló.
   *
   * @param startedAt inicio de la sincronización
   * @param finishedAt momento en que falló
   * @param reason qué falló, sin datos personales ni cuerpos de respuesta
   */
  void saveFailed(Instant startedAt, Instant finishedAt, String reason);

  /**
   * Busca la sincronización exitosa más reciente.
   *
   * @return su resultado, o vacío si no hay ninguna
   */
  Optional<SyncRun> findLastSucceeded();
}
