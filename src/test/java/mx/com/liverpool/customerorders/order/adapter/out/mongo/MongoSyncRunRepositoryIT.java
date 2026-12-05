package mx.com.liverpool.customerorders.order.adapter.out.mongo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import mx.com.liverpool.customerorders.RunningApplication;
import mx.com.liverpool.customerorders.order.adapter.out.mongo.SyncRunDocument.Status;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

/**
 * El historial de sincronizaciones contra MongoDB real: la última exitosa, las fallidas con su
 * motivo y el índice que borra los resultados viejos.
 */
@RunningApplication
class MongoSyncRunRepositoryIT {

  private static final Instant NOON = Instant.parse("2026-12-04T18:00:00Z");
  private static final String NO_ANSWER = "mockapi no respondió en /pedidos.";

  @Autowired
  private MongoSyncRunRepository repository;

  @Autowired
  private MongoTemplate mongoTemplate;

  @BeforeEach
  void startWithoutRuns() {
    mongoTemplate.remove(new Query(), SyncRunDocument.class);
  }

  @Test
  void theApplicationCreatesTheRetentionIndexAtStartup() {
    assertThat(mongoTemplate.indexOps(SyncRunDocument.class).getIndexInfo())
        .filteredOn(index -> index.getName().equals(MongoSyncRunRepository.RETENTION_INDEX))
        .singleElement()
        .satisfies(
            index ->
                assertThat(index.getExpireAfter()).contains(MongoSyncRunRepository.RETENTION));
  }

  @Test
  void findsTheLastSuccessfulRunIgnoringFailedOnes() {
    SyncRun newer = succeededAt(NOON.plus(Duration.ofMinutes(5)));
    repository.saveSucceeded(newer);
    repository.saveSucceeded(succeededAt(NOON));
    repository.saveFailed(
        NOON.plus(Duration.ofMinutes(10)), NOON.plus(Duration.ofMinutes(11)), NO_ANSWER);

    assertThat(repository.findLastSucceeded()).contains(newer);
  }

  @Test
  void withoutSuccessfulRunsThereIsNoLastOne() {
    repository.saveFailed(NOON, NOON.plusSeconds(1), NO_ANSWER);

    assertThat(repository.findLastSucceeded()).isEmpty();
  }

  @Test
  void keepsTheReasonOfFailedRunsWithoutCounts() {
    repository.saveFailed(NOON, NOON.plusSeconds(1), NO_ANSWER);

    assertThat(mongoTemplate.findAll(SyncRunDocument.class))
        .singleElement()
        .satisfies(
            run -> {
              assertThat(run.status()).isEqualTo(Status.FAILED);
              assertThat(run.failure()).isEqualTo(NO_ANSWER);
              assertThat(run.ordersReceived()).isNull();
            });
  }

  private static SyncRun succeededAt(Instant startedAt) {
    return new SyncRun(startedAt, startedAt.plusMillis(1_250), 8, 8, 0, 0, 0, 3);
  }
}
