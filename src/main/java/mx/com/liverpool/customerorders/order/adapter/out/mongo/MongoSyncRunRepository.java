package mx.com.liverpool.customerorders.order.adapter.out.mongo;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import mx.com.liverpool.customerorders.order.adapter.out.mongo.SyncRunDocument.Status;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import mx.com.liverpool.customerorders.order.application.port.out.SyncRunRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/**
 * Guarda el resultado de cada sincronización en la colección {@code sync_runs} de MongoDB.
 *
 * <p>Un índice TTL sobre {@code finishedAt} borra los resultados de más de 30 días; el mismo
 * índice sirve para encontrar la última sincronización exitosa.
 */
public class MongoSyncRunRepository implements SyncRunRepository {

  /** Nombre del índice que borra los resultados viejos. */
  public static final String RETENTION_INDEX = "finishedAt_ttl";

  /** Cuánto se conserva el resultado de cada sincronización. */
  public static final Duration RETENTION = Duration.ofDays(30);

  private final MongoTemplate mongoTemplate;

  /**
   * Crea el repositorio.
   *
   * @param mongoTemplate el acceso a MongoDB
   */
  public MongoSyncRunRepository(MongoTemplate mongoTemplate) {
    this.mongoTemplate = Objects.requireNonNull(mongoTemplate, "mongoTemplate");
  }

  /** Crea los índices de la colección si no existen. Se puede llamar más de una vez. */
  public void createIndexes() {
    mongoTemplate
        .indexOps(SyncRunDocument.class)
        .createIndex(
            new Index()
                .on(SyncRunDocument.FINISHED_AT, Sort.Direction.DESC)
                .expire(RETENTION)
                .named(RETENTION_INDEX));
  }

  @Override
  public void saveSucceeded(SyncRun run) {
    mongoTemplate.insert(SyncRunDocument.succeeded(run));
  }

  @Override
  public void saveFailed(Instant startedAt, Instant finishedAt, String reason) {
    mongoTemplate.insert(SyncRunDocument.failed(startedAt, finishedAt, reason));
  }

  @Override
  public Optional<SyncRun> findLastSucceeded() {
    Query query =
        Query.query(Criteria.where(SyncRunDocument.STATUS).is(Status.SUCCEEDED))
            .with(Sort.by(Sort.Direction.DESC, SyncRunDocument.FINISHED_AT))
            .limit(1);
    return Optional.ofNullable(mongoTemplate.findOne(query, SyncRunDocument.class))
        .map(SyncRunDocument::toSyncRun);
  }
}
