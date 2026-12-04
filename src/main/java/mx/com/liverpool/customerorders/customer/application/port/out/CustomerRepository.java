package mx.com.liverpool.customerorders.customer.application.port.out;

import java.util.Optional;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;

/**
 * Dónde se guardan los clientes.
 *
 * <p>Hace cumplir dos reglas que ningún cliente puede revisar por sí solo: el identificador y
 * el correo, este sin distinguir mayúsculas, son únicos. También detecta cambios simultáneos
 * con la versión de cada cliente.
 */
public interface CustomerRepository {

  /**
   * Busca a un cliente.
   *
   * @param customerId identificador del cliente
   * @return el cliente con su versión guardada, o vacío si no existe
   */
  Optional<Customer> findById(CustomerId customerId);

  /**
   * Guarda a un cliente nuevo.
   *
   * @param customer el cliente
   * @return el cliente como quedó guardado, con su versión
   * @throws mx.com.liverpool.customerorders.customer.domain.CustomerAlreadyExistsException si
   *     ya hay un cliente con ese identificador
   * @throws mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException si
   *     otro cliente ya tiene ese correo
   */
  Customer add(Customer customer);

  /**
   * Guarda los cambios de un cliente que ya existía, solo si su versión guardada sigue siendo
   * la del cliente recibido.
   *
   * @param customer el cliente con sus cambios y la versión con la que se leyó
   * @return el cliente como quedó guardado, con la versión siguiente
   * @throws VersionConflictException si el cliente guardado ya está en otra versión o ya no
   *     existe
   * @throws mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException si
   *     otro cliente ya tiene ese correo
   */
  Customer update(Customer customer);

  /**
   * Borra a un cliente para siempre.
   *
   * @param customerId identificador del cliente
   * @return {@code true} si existía y se borró
   */
  boolean delete(CustomerId customerId);

  /**
   * Lista a los clientes ordenados por identificador.
   *
   * @param pageRequest la página que se pide
   * @return la página de clientes
   */
  Page<Customer> findAll(PageRequest pageRequest);
}
