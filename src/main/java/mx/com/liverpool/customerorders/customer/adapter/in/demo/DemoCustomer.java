package mx.com.liverpool.customerorders.customer.adapter.in.demo;

import java.util.List;
import java.util.Objects;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerData;
import mx.com.liverpool.customerorders.customer.application.port.in.ShippingAddressData;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/**
 * Un cliente de la demo, con las direcciones de envío que se le agregan al darlo de alta.
 *
 * @param customerId identificador del cliente en el sistema de pedidos
 * @param data nombre, apellidos y correo
 * @param shippingAddresses direcciones de envío, en el orden en que se agregan
 */
public record DemoCustomer(
    CustomerId customerId, CustomerData data, List<ShippingAddressData> shippingAddresses) {

  /**
   * Crea el cliente de la demo.
   *
   * @throws NullPointerException si falta el identificador, los datos o la lista de direcciones
   */
  public DemoCustomer {
    Objects.requireNonNull(customerId, "customerId");
    Objects.requireNonNull(data, "data");
    shippingAddresses = List.copyOf(shippingAddresses);
  }
}
