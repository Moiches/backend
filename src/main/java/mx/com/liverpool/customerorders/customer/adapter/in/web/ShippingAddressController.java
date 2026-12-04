package mx.com.liverpool.customerorders.customer.adapter.in.web;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import mx.com.liverpool.customerorders.contract.ShippingAddressesApi;
import mx.com.liverpool.customerorders.contract.model.ShippingAddressDto;
import mx.com.liverpool.customerorders.contract.model.ShippingAddressRequestDto;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageShippingAddresses;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Atiende {@code /api/v1/customers/{userId}/addresses}: las direcciones de envío de un cliente.
 *
 * <p>Las rutas y las validaciones de entrada vienen de la interfaz generada del contrato.
 */
@RestController
public class ShippingAddressController implements ShippingAddressesApi {

  private final ManageShippingAddresses shippingAddresses;

  /**
   * Crea el controlador.
   *
   * @param shippingAddresses los casos de uso de direcciones de envío
   */
  public ShippingAddressController(ManageShippingAddresses shippingAddresses) {
    this.shippingAddresses = shippingAddresses;
  }

  @Override
  public ResponseEntity<ShippingAddressDto> addShippingAddress(
      String userId, ShippingAddressRequestDto request) {
    ShippingAddress address =
        shippingAddresses.addShippingAddress(
            new CustomerId(userId), CustomerWebMapper.toData(request));
    URI location =
        UriComponentsBuilder.fromPath(ShippingAddressesApi.PATH_GET_SHIPPING_ADDRESS)
            .buildAndExpand(userId, address.addressId())
            .encode()
            .toUri();
    return ResponseEntity.created(location).body(CustomerWebMapper.toDto(address));
  }

  @Override
  public ResponseEntity<List<ShippingAddressDto>> listShippingAddresses(String userId) {
    List<ShippingAddressDto> addresses =
        shippingAddresses.listShippingAddresses(new CustomerId(userId)).stream()
            .map(CustomerWebMapper::toDto)
            .toList();
    return ResponseEntity.ok(addresses);
  }

  @Override
  public ResponseEntity<ShippingAddressDto> getShippingAddress(String userId, UUID addressId) {
    ShippingAddress address =
        shippingAddresses.getShippingAddress(new CustomerId(userId), addressId);
    return ResponseEntity.ok(CustomerWebMapper.toDto(address));
  }

  @Override
  public ResponseEntity<ShippingAddressDto> updateShippingAddress(
      String userId, UUID addressId, ShippingAddressRequestDto request) {
    ShippingAddress address =
        shippingAddresses.updateShippingAddress(
            new CustomerId(userId), addressId, CustomerWebMapper.toData(request));
    return ResponseEntity.ok(CustomerWebMapper.toDto(address));
  }

  @Override
  public ResponseEntity<Void> deleteShippingAddress(String userId, UUID addressId) {
    shippingAddresses.deleteShippingAddress(new CustomerId(userId), addressId);
    return ResponseEntity.noContent().build();
  }
}
