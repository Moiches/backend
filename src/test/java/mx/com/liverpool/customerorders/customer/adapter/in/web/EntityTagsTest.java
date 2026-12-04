package mx.com.liverpool.customerorders.customer.adapter.in.web;

import static mx.com.liverpool.customerorders.customer.CustomerFixtures.MARIA;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import mx.com.liverpool.customerorders.customer.application.port.in.VersionCondition;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.Email;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Traducción entre la versión de un cliente y los encabezados {@code ETag} e {@code If-Match}. */
class EntityTagsTest {

  @Test
  void theEntityTagIsTheQuotedVersion() {
    Customer customer =
        Customer.restore(
            MARIA,
            "María",
            "Hernández",
            null,
            new Email("maria@example.com"),
            List.of(),
            List.of(),
            7);

    assertThat(EntityTags.of(customer)).isEqualTo("\"7\"");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "*", "\"3\", *"})
  void withoutIfMatchOrWithWildcardAnyVersionApplies(String ifMatch) {
    assertThat(EntityTags.versionCondition(ifMatch)).isEqualTo(VersionCondition.any());
  }

  @Test
  void ifMatchListsTheAcceptedVersions() {
    VersionCondition condition = EntityTags.versionCondition("\"2\", \"5\"");

    assertThat(condition.isMetBy(2)).isTrue();
    assertThat(condition.isMetBy(5)).isTrue();
    assertThat(condition.isMetBy(3)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"W/\"3\"", "3", "\"tres\"", "\"-3\"", "\"3.0\"", "\"99999999999999999999\""})
  void weakOrMalformedTagsNeverMatch(String ifMatch) {
    VersionCondition condition = EntityTags.versionCondition(ifMatch);

    assertThat(condition.isMetBy(3)).isFalse();
    assertThat(condition.isMetBy(Long.MAX_VALUE)).isFalse();
  }
}
