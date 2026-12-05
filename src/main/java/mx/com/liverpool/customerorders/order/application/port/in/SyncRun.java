package mx.com.liverpool.customerorders.order.application.port.in;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Resultado de una sincronización exitosa de la copia local con el sistema de pedidos.
 *
 * @param startedAt inicio de la sincronización
 * @param finishedAt fin de la sincronización
 * @param ordersReceived pedidos que llegaron del sistema de pedidos, válidos o no
 * @param inserted pedidos nuevos en la copia local
 * @param updated pedidos que ya estaban en la copia y cambiaron
 * @param deleted pedidos que ya no existen en el sistema de pedidos y salieron de la copia
 * @param skipped registros omitidos por datos inválidos, como un pedido sin {@code orderRef}
 * @param itemsWithoutDetail artículos que los pedidos mencionan pero que el sistema de pedidos no
 *     describe
 */
public record SyncRun(
    Instant startedAt,
    Instant finishedAt,
    int ordersReceived,
    int inserted,
    int updated,
    int deleted,
    int skipped,
    int itemsWithoutDetail) {

  /**
   * Crea el resultado.
   *
   * @throws IllegalArgumentException si termina antes de empezar o algún conteo es negativo
   */
  public SyncRun {
    Objects.requireNonNull(startedAt, "startedAt");
    Objects.requireNonNull(finishedAt, "finishedAt");
    if (finishedAt.isBefore(startedAt)) {
      throw new IllegalArgumentException("Una sincronización no termina antes de empezar.");
    }
    if (ordersReceived < 0
        || inserted < 0
        || updated < 0
        || deleted < 0
        || skipped < 0
        || itemsWithoutDetail < 0) {
      throw new IllegalArgumentException("Los conteos de una sincronización no son negativos.");
    }
  }

  /**
   * Calcula cuánto tardó la sincronización.
   *
   * @return el tiempo entre el inicio y el fin
   */
  public Duration duration() {
    return Duration.between(startedAt, finishedAt);
  }
}
