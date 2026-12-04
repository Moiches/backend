package mx.com.liverpool.customerorders.customer.adapter.out.mongo;

import java.util.UUID;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;

/** Una dirección de envío, embebida en el documento de su cliente. */
class ShippingAddressDocument {

  String addressId;
  String street;
  String exteriorNumber;
  String interiorNumber;
  String neighborhood;
  String postalCode;
  String municipality;
  String city;
  String state;
  String references;
  boolean isDefault;

  static ShippingAddressDocument from(ShippingAddress address) {
    ShippingAddressDocument document = new ShippingAddressDocument();
    document.addressId = address.addressId().toString();
    document.street = address.street();
    document.exteriorNumber = address.exteriorNumber();
    document.interiorNumber = address.interiorNumber();
    document.neighborhood = address.neighborhood();
    document.postalCode = address.postalCode();
    document.municipality = address.municipality();
    document.city = address.city();
    document.state = address.state();
    document.references = address.references();
    document.isDefault = address.isDefault();
    return document;
  }

  ShippingAddress toShippingAddress() {
    return new ShippingAddress(
        UUID.fromString(addressId),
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
