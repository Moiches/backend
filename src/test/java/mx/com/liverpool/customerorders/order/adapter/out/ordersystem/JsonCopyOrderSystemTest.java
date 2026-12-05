package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.ITEM_WITHOUT_DETAIL;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.REPEATED_SPACES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import mx.com.liverpool.customerorders.order.RealOrderRecords;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystemException;
import org.junit.jupiter.api.Test;

/** La copia JSON del sistema de pedidos: los registros reales de mockapi, sin red. */
class JsonCopyOrderSystemTest {

  private final ObjectMapper objectMapper = new ObjectMapper();
  private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
  private final AntiCorruptionLayer antiCorruptionLayer = new AntiCorruptionLayer(registry);

  @Test
  void translatesTheRecordsOfTheCopy() {
    DownloadedOrders downloaded =
        new JsonCopyOrderSystem(objectMapper, antiCorruptionLayer).download();

    assertThat(downloaded.orders()).hasSize(8);
    assertThat(downloaded.ordersReceived()).isEqualTo(8);
    assertThat(downloaded.skipped()).isZero();
    assertThat(downloaded)
        .isEqualTo(
            new AntiCorruptionLayer(new SimpleMeterRegistry())
                .translate(RealOrderRecords.orders(), RealOrderRecords.items()));
  }

  @Test
  void reportsTheDirtyDataOfTheCopy() {
    new JsonCopyOrderSystem(objectMapper, antiCorruptionLayer).download();

    assertThat(countOf(REPEATED_SPACES)).isEqualTo(2);
    assertThat(countOf(ITEM_WITHOUT_DETAIL)).isEqualTo(3);
    assertThat(
            registry.find(DirtyDataReporter.METRIC).counters().stream()
                .mapToDouble(Counter::count)
                .sum())
        .as("ningún otro dato sucio")
        .isEqualTo(5);
  }

  @Test
  void failsWhenTheCopyDoesNotExist() {
    JsonCopyOrderSystem orderSystem =
        new JsonCopyOrderSystem(
            objectMapper,
            antiCorruptionLayer,
            "json-copy/missing.json",
            JsonCopyOrderSystem.ITEMS_RESOURCE);

    assertThatThrownBy(orderSystem::download)
        .isInstanceOf(OrderSystemException.class)
        .hasMessage("No existe la copia json-copy/missing.json.");
  }

  @Test
  void failsWhenTheCopyIsAnObject() {
    JsonCopyOrderSystem orderSystem =
        new JsonCopyOrderSystem(
            objectMapper,
            antiCorruptionLayer,
            JsonCopyOrderSystem.ORDERS_RESOURCE,
            "json-copy/not-a-list.json");

    assertThatThrownBy(orderSystem::download)
        .isInstanceOf(OrderSystemException.class)
        .hasMessage("La copia json-copy/not-a-list.json no es una lista de registros.");
  }

  private double countOf(DirtyDataReason reason) {
    return registry.get(DirtyDataReporter.METRIC).tag("reason", reason.name()).counter().count();
  }
}
