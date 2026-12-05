package mx.com.liverpool.customerorders.order.adapter.out.shedlock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import mx.com.liverpool.customerorders.RunningApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

/**
 * El candado de la sincronización contra MongoDB real: mientras una corrida lo tiene, ninguna
 * otra corre, y al terminar, bien o mal, lo suelta.
 */
@RunningApplication
class ShedLockSyncLockIT {

  private static final long TIMEOUT_SECONDS = 10;

  @Autowired
  private ShedLockSyncLock lock;

  @Autowired
  private MongoTemplate mongoTemplate;

  @BeforeEach
  void startWithoutLocks() {
    mongoTemplate.remove(new Query(), ShedLockSyncLock.COLLECTION);
  }

  @Test
  void onlyOneRunHoldsTheLock() throws Exception {
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService otherInstance = Executors.newSingleThreadExecutor();
    try {
      final Future<Optional<String>> first =
          otherInstance.submit(
              () ->
                  lock.runExclusively(
                      () -> {
                        locked.countDown();
                        await(release);
                        return "primera";
                      }));
      assertThat(locked.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();

      assertThat(lock.runExclusively(() -> "segunda")).isEmpty();

      release.countDown();
      assertThat(first.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).contains("primera");
      assertThat(lock.runExclusively(() -> "tercera")).contains("tercera");
    } finally {
      release.countDown();
      otherInstance.shutdownNow();
    }
  }

  @Test
  void releasesTheLockWhenTheRunFails() {
    assertThatThrownBy(
            () ->
                lock.runExclusively(
                    () -> {
                      throw new IllegalStateException("falla a media sincronización");
                    }))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("falla a media sincronización");

    assertThat(lock.runExclusively(() -> "siguiente")).contains("siguiente");
  }

  private static void await(CountDownLatch latch) {
    try {
      if (!latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
        throw new IllegalStateException("La prueba no soltó el candado a tiempo.");
      }
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(interrupted);
    }
  }
}
