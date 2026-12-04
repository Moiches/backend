package mx.com.liverpool.customerorders.customer.application.port.in;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** Condiciones sobre la versión de un cliente. */
class VersionConditionTest {

  @Test
  void anyAcceptsEveryVersion() {
    assertThat(VersionCondition.any().isMetBy(0)).isTrue();
    assertThat(VersionCondition.any().isMetBy(Long.MAX_VALUE)).isTrue();
  }

  @Test
  void oneOfAcceptsOnlyTheListedVersions() {
    VersionCondition condition = VersionCondition.oneOf(Set.of(2L, 5L));

    assertThat(condition.isMetBy(2)).isTrue();
    assertThat(condition.isMetBy(5)).isTrue();
    assertThat(condition.isMetBy(3)).isFalse();
  }

  @Test
  void oneOfWithoutVersionsIsNeverMet() {
    assertThat(VersionCondition.oneOf(Set.of()).isMetBy(0)).isFalse();
  }
}
