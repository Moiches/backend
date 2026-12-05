package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;

/**
 * Deja constancia de los datos sucios de cada descarga: una línea de log por motivo, con los
 * registros afectados, y un contador por motivo.
 *
 * <p>Los motivos que omiten registros van al log como advertencia; los demás, como información.
 * El contador es {@value #METRIC}, con el motivo en la etiqueta {@code reason}; existe desde el
 * arranque para cada motivo, aunque valga 0.
 */
final class DirtyDataReporter {

  /** Nombre del contador de datos sucios. */
  static final String METRIC = "orders.sync.dirty.data";

  private static final Logger logger = LoggerFactory.getLogger(DirtyDataReporter.class);

  /** Registros que se nombran por motivo; del resto solo se dice cuántos son. */
  private static final int MAX_RECORDS_IN_LOG = 20;

  private final Map<DirtyDataReason, Counter> counters = new EnumMap<>(DirtyDataReason.class);

  DirtyDataReporter(MeterRegistry meterRegistry) {
    for (DirtyDataReason reason : DirtyDataReason.values()) {
      counters.put(
          reason,
          Counter.builder(METRIC)
              .description("Datos sucios del sistema de pedidos, por motivo")
              .tag("reason", reason.name())
              .register(meterRegistry));
    }
  }

  /**
   * Registra los datos sucios de una descarga.
   *
   * @param dirtyData los datos sucios, en el orden en que aparecieron
   */
  void report(List<DirtyData> dirtyData) {
    Map<DirtyDataReason, List<String>> recordsByReason =
        dirtyData.stream()
            .collect(
                Collectors.groupingBy(
                    DirtyData::reason,
                    () -> new EnumMap<>(DirtyDataReason.class),
                    Collectors.mapping(DirtyData::record, Collectors.toList())));
    recordsByReason.forEach(
        (reason, records) -> {
          counters.get(reason).increment(records.size());
          logger
              .atLevel(reason.skipsRecord() ? Level.WARN : Level.INFO)
              .addKeyValue("reason", reason.name())
              .addKeyValue("records", records.size())
              .log(
                  "Sistema de pedidos: {} en {} registro(s): {}.",
                  reason.description(),
                  records.size(),
                  names(records));
        });
  }

  /**
   * Nombra los registros de un motivo para el log.
   *
   * @param records los registros afectados
   * @return los primeros {@value #MAX_RECORDS_IN_LOG}, separados por comas, y cuántos faltan
   */
  static String names(List<String> records) {
    if (records.size() <= MAX_RECORDS_IN_LOG) {
      return String.join(", ", records);
    }
    return String.join(", ", records.subList(0, MAX_RECORDS_IN_LOG))
        + " y "
        + (records.size() - MAX_RECORDS_IN_LOG)
        + " más";
  }
}
