package mx.com.liverpool.customerorders.customer.application.port.in;

import java.util.UUID;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;

/**
 * Datos de una dirección de envío, sin su identificador, que lo asigna el servicio.
 *
 * @param street calle
 * @param exteriorNumber número exterior
 * @param interiorNumber número interior, o {@code null} si no tiene
 * @param neighborhood colonia
 * @param postalCode código postal de 5 dígitos
 * @param municipality alcaldía o municipio
 * @param city ciudad
 * @param state estado
 * @param references referencias para encontrar el lugar, o {@code null} si no tiene
 * @param isDefault {@code true} para volverla la dirección predeterminada
 */
public record ShippingAddressData(
    String street,
    String exteriorNumber,
    String interiorNumber,
    String neighborhood,
    String postalCode,
    String municipality,
    String city,
    String state,
    String references,
    boolean isDefault) {

  /**
   * Arma la dirección de envío con su identificador.
   *
   * @param addressId identificador de la dirección
   * @return la dirección, con {@code isDefault} tal como se pidió
   * @throws mx.com.liverpool.customerorders.shared.domain.InvalidValueException si algún dato
   *     no cumple sus reglas
   */
  public ShippingAddress toShippingAddress(UUID addressId) {
    return new ShippingAddress(
        addressId,
        street,
        exteriorNumber,
        interiorNumber,
        neighborhood,
        postalCode,
        municipality,
        city,
        state,
        references,
        isDefault);
  }
}
