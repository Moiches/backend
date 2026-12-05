package mx.com.liverpool.customerorders.customer.application;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import mx.com.liverpool.customerorders.customer.application.port.out.CustomerRepository;
import mx.com.liverpool.customerorders.customer.application.port.out.VersionConflictException;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.CustomerAlreadyExistsException;
import mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;

/**
 * Repositorio de clientes en memoria, con las mismas reglas que el de MongoDB: identificador y
 * correo únicos, orden por identificador, concurrencia optimista por versión y recálculo de
 * pedidos que solo cambia a quien cambió.
 *
 * <p>Guarda copias, como una base de datos: cambiar un cliente leído no cambia el guardado
 * hasta llamar a {@link #update(Customer)}.
 */
public class InMemoryCustomerRepository implements CustomerRepository {

  private final Map<String, Customer> customers = new TreeMap<>();
  private int pendingConcurrentChanges;

  /**
   * Hace que, antes de cada una de las siguientes actualizaciones, otro cambio se guarde
   * primero sobre el mismo cliente.
   *
   * @param changes cuántas actualizaciones pierden la carrera
   */
  public synchronized void simulateConcurrentChanges(int changes) {
    pendingConcurrentChanges = changes;
  }

  /** Borra a todos los clientes y deja de simular cambios simultáneos. */
  public synchronized void clear() {
    customers.clear();
    pendingConcurrentChanges = 0;
  }

  @Override
  public synchronized Optional<Customer> findById(CustomerId customerId) {
    return Optional.ofNullable(customers.get(customerId.value())).map(c -> copy(c, c.version()));
  }

  @Override
  public synchronized boolean exists(CustomerId customerId) {
    return customers.containsKey(customerId.value());
  }

  @Override
  public synchronized Customer add(Customer customer) {
    if (customers.containsKey(customer.id().value())) {
      throw new CustomerAlreadyExistsException(customer.id());
    }
    checkEmailIsFree(customer);
    return store(customer, customer.version());
  }

  @Override
  public synchronized Customer update(Customer customer) {
    Customer current = customers.get(customer.id().value());
    if (current != null && pendingConcurrentChanges > 0) {
      pendingConcurrentChanges--;
      current = store(current, current.version() + 1);
    }
    if (current == null || current.version() != customer.version()) {
      throw new VersionConflictException(customer.id(), customer.version());
    }
    checkEmailIsFree(customer);
    return store(customer, customer.version() + 1);
  }

  @Override
  public synchronized boolean delete(CustomerId customerId) {
    return customers.remove(customerId.value()) != null;
  }

  @Override
  public synchronized Page<Customer> findAll(PageRequest pageRequest) {
    List<Customer> content =
        customers.values().stream()
            .skip(pageRequest.offset())
            .limit(pageRequest.size())
            .map(c -> copy(c, c.version()))
            .toList();
    return new Page<>(content, pageRequest, customers.size());
  }

  @Override
  public synchronized int replaceOrders(Map<CustomerId, List<OrderNumber>> ordersByCustomer) {
    int changed = 0;
    for (Customer customer : List.copyOf(customers.values())) {
      List<OrderNumber> orders = ordersByCustomer.getOrDefault(customer.id(), List.of());
      if (!customer.orders().equals(orders)) {
        Customer updated = copy(customer, customer.version() + 1);
        updated.replaceOrders(orders);
        customers.put(customer.id().value(), updated);
        changed++;
      }
    }
    return changed;
  }

  private void checkEmailIsFree(Customer customer) {
    boolean taken =
        customers.values().stream()
            .anyMatch(
                other ->
                    !other.id().equals(customer.id())
                        && other.email().key().equals(customer.email().key()));
    if (taken) {
      throw new EmailAlreadyRegisteredException();
    }
  }

  private Customer store(Customer customer, long version) {
    customers.put(customer.id().value(), copy(customer, version));
    return copy(customer, version);
  }

  private static Customer copy(Customer customer, long version) {
    return Customer.restore(
        customer.id(),
        customer.firstName(),
        customer.paternalLastName(),
        customer.maternalLastName(),
        customer.email(),
        customer.shippingAddresses(),
        customer.orders(),
        version);
  }
}
