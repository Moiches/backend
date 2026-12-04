package mx.com.liverpool.customerorders.customer.application.port.in;

import java.util.List;
import java.util.UUID;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/**
 * Casos de uso para las direcciones de envío de un cliente.
 *
 * <p>Si otros cambios simultáneos al mismo cliente ganan todos los intentos de guardar, los
 * cambios lanzan {@link ConcurrentUpdateException}.
 */
public interface ManageShippingAddresses {

  /**
   * Agrega una dirección de envío al cliente.
   *
   * @param customerId identificador del cliente
   * @param data los datos de la dirección
   * @return la dirección como quedó, con su identificador y su marca de predeterminada
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException si el
   *     cliente no existe
   * @throws mx.com.liverpool.customerorders.customer.domain.AddressLimitReachedException si el
   *     cliente ya tiene el máximo de direcciones
   */
  ShippingAddress addShippingAddress(CustomerId customerId, ShippingAddressData data);

  /**
   * Lista las direcciones de envío del cliente en el orden en que se agregaron.
   *
   * @param customerId identificador del cliente
   * @return las direcciones; una lista vacía si no tiene
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException si el
   *     cliente no existe
   */
  List<ShippingAddress> listShippingAddresses(CustomerId customerId);

  /**
   * Consulta una dirección de envío del cliente.
   *
   * @param customerId identificador del cliente
   * @param addressId identificador de la dirección
   * @return la dirección
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException si el
   *     cliente no existe
   * @throws mx.com.liverpool.customerorders.customer.domain.ShippingAddressNotFoundException si
   *     el cliente no tiene esa dirección
   */
  ShippingAddress getShippingAddress(CustomerId customerId, UUID addressId);

  /**
   * Reemplaza los datos de una dirección de envío del cliente.
   *
   * @param customerId identificador del cliente
   * @param addressId identificador de la dirección
   * @param data los datos nuevos
   * @return la dirección como quedó, con su marca de predeterminada
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException si el
   *     cliente no existe
   * @throws mx.com.liverpool.customerorders.customer.domain.ShippingAddressNotFoundException si
   *     el cliente no tiene esa dirección
   */
  ShippingAddress updateShippingAddress(
      CustomerId customerId, UUID addressId, ShippingAddressData data);

  /**
   * Borra una dirección de envío del cliente.
   *
   * @param customerId identificador del cliente
   * @param addressId identificador de la dirección
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException si el
   *     cliente no existe
   * @throws mx.com.liverpool.customerorders.customer.domain.ShippingAddressNotFoundException si
   *     el cliente no tiene esa dirección
   */
  void deleteShippingAddress(CustomerId customerId, UUID addressId);
}
