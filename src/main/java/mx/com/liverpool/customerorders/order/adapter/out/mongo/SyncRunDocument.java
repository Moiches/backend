package mx.com.liverpool.customerorders.order.adapter.out.mongo;

import java.time.Instant;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * El resultado de una sincronización en la colección {@code sync_runs}.
 *
 * <p>Una sincronización fallida guarda el motivo y deja nulas las cuentas.
 *
 * @param id identificador del documento
 * @param status si la sincronización terminó bien o falló
 * @param startedAt inicio
 * @param finishedAt fin; de él depende que el documento se borre a los 30 días
 * @param ordersReceived pedidos que llegaron, o nulo si falló
 * @param inserted pedidos nuevos en la copia, o nulo si falló
 * @param updated pedidos que cambiaron, o nulo si falló
 * @param deleted pedidos que salieron de la copia, o nulo si falló
 * @param skipped registros omitidos por datos inválidos, o nulo si falló
 * @param itemsWithoutDetail artículos sin detalle, o nulo si falló
 * @param failure qué falló, o nulo si terminó bien
 */
@Document(SyncRunDocument.COLLECTION)
record SyncRunDocument(
    @Id ObjectId id,
    Status status,
    Instant startedAt,
    Instant finishedAt,
    Integer ordersReceived,
    Integer inserted,
    Integer updated,
    Integer deleted,
    Integer skipped,
    Integer itemsWithoutDetail,
    String failure) {

  static final String COLLECTION = "sync_runs";
  static final String STATUS = "status";
  static final String FINISHED_AT = "finishedAt";

  /** Cómo terminó la sincronización. */
  enum Status {
    SUCCEEDED,
    FAILED
  }

  static SyncRunDocument succeeded(SyncRun run) {
    return new SyncRunDocument(
        new ObjectId(),
        Status.SUCCEEDED,
        run.startedAt(),
        run.finishedAt(),
        run.ordersReceived(),
        run.inserted(),
        run.updated(),
        run.deleted(),
        run.skipped(),
        run.itemsWithoutDetail(),
        null);
  }

  static SyncRunDocument failed(Instant startedAt, Instant finishedAt, String failure) {
    return new SyncRunDocument(
        new ObjectId(),
        Status.FAILED,
        startedAt,
        finishedAt,
        null,
        null,
        null,
        null,
        null,
        null,
        failure);
  }

  SyncRun toSyncRun() {
    return new SyncRun(
        startedAt,
        finishedAt,
        ordersReceived,
        inserted,
        updated,
        deleted,
        skipped,
        itemsWithoutDetail);
  }
}
