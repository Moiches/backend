package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.INVALID_USER_ID;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.ITEM_WITHOUT_DETAIL;
import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** El registro de los datos sucios en las métricas y en el log. */
class DirtyDataReporterTest {

  private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
  private final DirtyDataReporter reporter = new DirtyDataReporter(registry);

  @Test
  void countsEachReasonAcrossDownloads() {
    reporter.report(
        List.of(
            new DirtyData(ITEM_WITHOUT_DETAIL, "artículo 30100916760987-1132351437"),
            new DirtyData(ITEM_WITHOUT_DETAIL, "artículo 632005897-749826482"),
            new DirtyData(INVALID_USER_ID, "pedido 3010091676")));
    reporter.report(List.of(new DirtyData(ITEM_WITHOUT_DETAIL, "artículo 632005897-749826482")));

    assertThat(countOf(ITEM_WITHOUT_DETAIL)).isEqualTo(3);
    assertThat(countOf(INVALID_USER_ID)).isOne();
  }

  @Test
  void everyReasonHasItsCounterFromTheStart() {
    assertThat(registry.find(DirtyDataReporter.METRIC).counters())
        .hasSize(DirtyDataReason.values().length)
        .allSatisfy(counter -> assertThat(counter.count()).isZero());
  }

  @Test
  void namesUpToTwentyRecordsPerReason() {
    List<String> records = IntStream.rangeClosed(1, 25).mapToObj(i -> "pedido " + i).toList();

    assertThat(DirtyDataReporter.names(records))
        .startsWith("pedido 1, pedido 2, ")
        .endsWith("pedido 20 y 5 más");
    assertThat(DirtyDataReporter.names(records.subList(0, 2))).isEqualTo("pedido 1, pedido 2");
  }

  private double countOf(DirtyDataReason reason) {
    return registry.get(DirtyDataReporter.METRIC).tag("reason", reason.name()).counter().count();
  }
}
