package mx.com.liverpool.customerorders.order.application.port.in;

import java.util.Optional;

/** Consulta el estado de la sincronización, por ejemplo para el detalle de salud. */
public interface QuerySyncStatus {

  /**
   * Busca la última sincronización exitosa.
   *
   * @return su resultado, o vacío si todavía no hay ninguna
   */
  Optional<SyncRun> lastSuccessfulRun();
}
