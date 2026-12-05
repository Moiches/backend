package mx.com.liverpool.customerorders.order.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Fecha estimada de entrega: día en que se espera entregar un pedido.
 *
 * <p>El examen y el sistema de pedidos la llaman {@code orderStatus}, aunque es una fecha y no
 * un estado (ADR-0005).
 *
 * @param value el día
 */
public record EstimatedDeliveryDate(LocalDate value) {

  /** Crea la fecha estimada de entrega. */
  public EstimatedDeliveryDate {
    Objects.requireNonNull(value, "value");
  }

  @Override
  public String toString() {
    return value.toString();
  }
}
