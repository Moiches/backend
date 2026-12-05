package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import java.util.Objects;

/**
 * Un dato sucio que encontró la capa anticorrupción.
 *
 * @param reason por qué el dato está sucio
 * @param record el registro donde apareció, como {@code "pedido 3010091676"}
 */
record DirtyData(DirtyDataReason reason, String record) {

  /** Crea el dato sucio. */
  DirtyData {
    Objects.requireNonNull(reason, "reason");
    Objects.requireNonNull(record, "record");
  }
}
