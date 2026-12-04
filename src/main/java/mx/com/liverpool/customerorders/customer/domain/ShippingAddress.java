package mx.com.liverpool.customerorders.customer.domain;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import mx.com.liverpool.customerorders.shared.domain.Texts;

/**
 * Dirección de envío: lugar al que se entregan los pedidos de un cliente.
 *
 * <p>Los textos se guardan sin espacios en los extremos. Quién es la dirección predeterminada
 * lo decide el {@link Customer}: al agregar o cambiar una dirección, {@code isDefault} es lo
 * que se pidió, y el cliente responde con la dirección como quedó.
 *
 * @param addressId identificador de la dirección, asignado por el servicio
 * @param street calle
 * @param exteriorNumber número exterior
 * @param interiorNumber número interior, o {@code null} si no tiene
 * @param neighborhood colonia
 * @param postalCode código postal de 5 dígitos
 * @param municipality alcaldía o municipio
 * @param city ciudad
 * @param state estado
 * @param references referencias para encontrar el lugar, o {@code null} si no tiene
 * @param isDefault si es la dirección predeterminada del cliente
 */
public record ShippingAddress(
    UUID addressId,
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

  private static final Pattern POSTAL_CODE = Pattern.compile("\\d{5}");

  /**
   * Crea la dirección.
   *
   * @throws InvalidValueException si algún dato no cumple sus reglas
   */
  public ShippingAddress {
    Objects.requireNonNull(addressId, "addressId");
    street = Texts.required("street", street, 150);
    exteriorNumber = Texts.required("exteriorNumber", exteriorNumber, 20);
    interiorNumber = Texts.optional("interiorNumber", interiorNumber, 20);
    neighborhood = Texts.required("neighborhood", neighborhood, 100);
    postalCode = Texts.required("postalCode", postalCode, 5);
    if (!POSTAL_CODE.matcher(postalCode).matches()) {
      throw new InvalidValueException("postalCode", "Debe tener 5 dígitos.");
    }
    municipality = Texts.required("municipality", municipality, 100);
    city = Texts.required("city", city, 100);
    state = Texts.required("state", state, 100);
    references = Texts.optional("references", references, 250);
  }

  /**
   * Devuelve la misma dirección con otra marca de predeterminada.
   *
   * @param isDefault si debe quedar como predeterminada
   * @return la dirección con la marca indicada
   */
  public ShippingAddress withDefault(boolean isDefault) {
    if (isDefault == this.isDefault) {
      return this;
    }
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
