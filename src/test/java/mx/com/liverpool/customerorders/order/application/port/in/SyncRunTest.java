package mx.com.liverpool.customerorders.order.application.port.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** El resultado de una sincronización. */
class SyncRunTest {

  private static final Instant START = Instant.parse("2026-12-04T20:00:00.120Z");
  private static final Instant END = Instant.parse("2026-12-04T20:00:01.480Z");

  @Test
  void measuresItsDuration() {
    SyncRun run = new SyncRun(START, END, 8, 8, 0, 0, 0, 3);

    assertThat(run.duration()).isEqualTo(Duration.ofMillis(1360));
  }

  @Test
  void doesNotFinishBeforeItStarts() {
    assertThatThrownBy(() -> new SyncRun(END, START, 8, 8, 0, 0, 0, 3))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 2, 3, 4, 5})
  void hasNoNegativeCounts(int negativeCount) {
    int[] counts = {8, 8, 0, 0, 0, 3};
    counts[negativeCount] = -1;

    assertThatThrownBy(
            () ->
                new SyncRun(
                    START, END, counts[0], counts[1], counts[2], counts[3], counts[4], counts[5]))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
