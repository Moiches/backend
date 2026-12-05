package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import com.fasterxml.jackson.databind.JsonNode;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;

/**
 * Capa anticorrupción entre el sistema de pedidos y Pedidos (ADR-0001).
 *
 * <p>Traduce los registros crudos de {@code /pedidos} y {@code /items} a pedidos del dominio, y
 * deja constancia de los datos sucios en el log y en la métrica {@code orders.sync.dirty.data}.
 * La usan los dos orígenes del sistema de pedidos: mockapi y la copia JSON.
 */
public final class AntiCorruptionLayer {

  private final OrderTranslator translator = new OrderTranslator();
  private final DirtyDataReporter reporter;

  /**
   * Crea la capa.
   *
   * @param meterRegistry dónde se cuentan los datos sucios
   */
  public AntiCorruptionLayer(MeterRegistry meterRegistry) {
    this.reporter = new DirtyDataReporter(meterRegistry);
  }

  /**
   * Traduce una descarga completa y deja constancia de sus datos sucios.
   *
   * @param orderRecords los registros de {@code /pedidos}
   * @param itemRecords los registros de {@code /items}
   * @return los pedidos válidos y cuántos registros llegaron y se omitieron
   */
  DownloadedOrders translate(List<JsonNode> orderRecords, List<JsonNode> itemRecords) {
    Translation translation = translator.translate(orderRecords, itemRecords);
    reporter.report(translation.dirtyData());
    return translation.toDownloadedOrders();
  }
}
