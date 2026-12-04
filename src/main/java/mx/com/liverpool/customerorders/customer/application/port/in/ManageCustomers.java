package mx.com.liverpool.customerorders.customer.application.port.in;

import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;

/** Casos de uso para dar de alta, consultar, cambiar y borrar clientes. */
public interface ManageCustomers {

  /**
   * Da de alta a un cliente.
   *
   * @param customerId identificador del cliente en el sistema de pedidos
   * @param data nombre, apellidos y correo
   * @return el cliente guardado, con su versión
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerAlreadyExistsException si
   *     ya hay un cliente con ese identificador
   * @throws mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException si
   *     otro cliente ya tiene ese correo
   */
  Customer register(CustomerId customerId, CustomerData data);

  /**
   * Consulta a un cliente.
   *
   * @param customerId identificador del cliente
   * @return el cliente, con su versión
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException si no
   *     existe
   */
  Customer get(CustomerId customerId);

  /**
   * Lista a los clientes ordenados por identificador.
   *
   * @param pageRequest la página que se pide
   * @return la página de clientes
   */
  Page<Customer> list(PageRequest pageRequest);

  /**
   * Reemplaza el nombre, los apellidos y el correo de un cliente.
   *
   * @param customerId identificador del cliente
   * @param data los datos nuevos
   * @param condition la versión en la que debe estar el cliente para aplicar el cambio
   * @return el cliente guardado, con su versión nueva
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException si no
   *     existe
   * @throws mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException si
   *     otro cliente ya tiene ese correo
   * @throws CustomerChangedException si el cliente no está en una versión que cumpla la
   *     condición
   * @throws ConcurrentUpdateException si otros cambios simultáneos ganaron todos los intentos
   */
  Customer update(CustomerId customerId, CustomerData data, VersionCondition condition);

  /**
   * Borra a un cliente y sus direcciones de envío para siempre (ADR-0009).
   *
   * @param customerId identificador del cliente
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException si no
   *     existe
   */
  void delete(CustomerId customerId);
}
