package mx.com.liverpool.customerorders.search.domain;

import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;

/**
 * Cuántos resultados devuelve como máximo una búsqueda.
 *
 * @param value el máximo, de 1 a {@value #MAX}
 */
public record ResultLimit(int value) {

  /** Máximo que se usa si la búsqueda no pide otro. */
  public static final int DEFAULT = 10;

  /** El mayor máximo que se puede pedir. */
  public static final int MAX = 50;

  /**
   * Crea el límite.
   *
   * @throws InvalidValueException si está fuera de rango
   */
  public ResultLimit {
    if (value < 1 || value > MAX) {
      throw new InvalidValueException("limit", "Debe estar entre 1 y " + MAX + ".");
    }
  }

  /**
   * Crea el límite que pide una búsqueda, o el de omisión si no pide ninguno.
   *
   * @param value el máximo pedido, o {@code null}
   * @return el límite
   * @throws InvalidValueException si el máximo pedido está fuera de rango
   */
  public static ResultLimit of(Integer value) {
    return new ResultLimit(value == null ? DEFAULT : value);
  }
}
