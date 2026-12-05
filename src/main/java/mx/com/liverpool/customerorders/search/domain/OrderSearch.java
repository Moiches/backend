package mx.com.liverpool.customerorders.search.domain;

import java.util.Objects;
import java.util.Optional;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;

/**
 * Una búsqueda de pedidos. Trae al menos uno de sus tres parámetros, y el pedido debe cumplir
 * todos los que trae.
 *
 * <p>Cada parámetro tiene sus estrategias (ADR-0011): el número de pedido y la fecha estimada de
 * entrega solo coinciden exactos o por prefijo, porque un dígito distinto ya es otro pedido u
 * otra fecha; la tienda tolera además un error de ortografía.
 *
 * @param orderRef número de pedido o su inicio
 * @param orderStatus fecha estimada de entrega o su inicio, en ISO o en dd/mm/aaaa
 * @param storeName tienda o su inicio
 * @param limit máximo de resultados
 */
public record OrderSearch(
    Optional<SearchTerm> orderRef,
    Optional<SearchTerm> orderStatus,
    Optional<SearchTerm> storeName,
    ResultLimit limit) {

  /**
   * Crea la búsqueda.
   *
   * @throws InvalidValueException si no trae ningún parámetro
   */
  public OrderSearch {
    Objects.requireNonNull(orderRef, "orderRef");
    Objects.requireNonNull(orderStatus, "orderStatus");
    Objects.requireNonNull(storeName, "storeName");
    Objects.requireNonNull(limit, "limit");
    if (orderRef.isEmpty() && orderStatus.isEmpty() && storeName.isEmpty()) {
      throw new InvalidValueException(
          "orderRef", "Hace falta al menos uno de orderRef, orderStatus y storeName.");
    }
  }

  /**
   * Revisa y normaliza los parámetros de una búsqueda de pedidos.
   *
   * @param orderRef número de pedido o su inicio, o {@code null}
   * @param orderStatus fecha estimada de entrega o su inicio, o {@code null}
   * @param storeName tienda o su inicio, o {@code null}
   * @param limit máximo de resultados, o {@code null} para el de omisión
   * @return la búsqueda
   * @throws InvalidValueException si algún parámetro no es válido o si no llega ninguno
   */
  public static OrderSearch of(
      String orderRef, String orderStatus, String storeName, Integer limit) {
    return new OrderSearch(
        optional("orderRef", orderRef),
        optional("orderStatus", orderStatus),
        optional("storeName", storeName),
        ResultLimit.of(limit));
  }

  private static Optional<SearchTerm> optional(String field, String text) {
    return Optional.ofNullable(text).map(value -> SearchTerm.of(field, value));
  }
}
