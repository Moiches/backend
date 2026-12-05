package mx.com.liverpool.customerorders.customer.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import mx.com.liverpool.customerorders.customer.application.port.in.ConcurrentUpdateException;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerChangedException;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerData;
import mx.com.liverpool.customerorders.customer.application.port.in.ListCustomerOrders;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageCustomers;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageShippingAddresses;
import mx.com.liverpool.customerorders.customer.application.port.in.RefreshCustomerOrders;
import mx.com.liverpool.customerorders.customer.application.port.in.ShippingAddressData;
import mx.com.liverpool.customerorders.customer.application.port.in.VersionCondition;
import mx.com.liverpool.customerorders.customer.application.port.out.CustomerRepository;
import mx.com.liverpool.customerorders.customer.application.port.out.VersionConflictException;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;
import mx.com.liverpool.customerorders.order.application.port.in.OrderView;
import mx.com.liverpool.customerorders.order.application.port.in.QueryOrders;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;

/**
 * Casos de uso de clientes, de sus direcciones de envío y de sus pedidos.
 *
 * <p>Cada cambio lee al cliente, le aplica la regla del dominio y lo guarda solo si nadie lo
 * cambió entretanto. Si otro cambio se guardó primero, lo vuelve a leer y repite el cambio,
 * hasta {@value #MAX_ATTEMPTS} veces. Así, dos solicitudes simultáneas no dejan a un cliente
 * con 11 direcciones ni con dos predeterminadas.
 *
 * <p>Los pedidos los consulta a Pedidos por su puerto de entrada: al dar de alta a un cliente,
 * para llenar {@code orders}, y tras cada sincronización, para recalcularlo en todos.
 */
public final class CustomerService
    implements ManageCustomers, ManageShippingAddresses, ListCustomerOrders, RefreshCustomerOrders {

  /** Intentos para guardar un cambio cuando otros cambios simultáneos se guardan primero. */
  public static final int MAX_ATTEMPTS = 3;

  private final CustomerRepository repository;
  private final QueryOrders orders;
  private final Supplier<UUID> addressIds;

  /**
   * Crea el servicio.
   *
   * @param repository dónde se guardan los clientes
   * @param orders las consultas de Pedidos sobre la copia local de los pedidos
   * @param addressIds de dónde salen los identificadores de las direcciones nuevas
   */
  public CustomerService(
      CustomerRepository repository, QueryOrders orders, Supplier<UUID> addressIds) {
    this.repository = Objects.requireNonNull(repository, "repository");
    this.orders = Objects.requireNonNull(orders, "orders");
    this.addressIds = Objects.requireNonNull(addressIds, "addressIds");
  }

  @Override
  public Customer register(CustomerId customerId, CustomerData data) {
    Customer customer =
        Customer.register(
            customerId,
            data.firstName(),
            data.paternalLastName(),
            data.maternalLastName(),
            data.email());
    customer.replaceOrders(orders.orderNumbersOf(customerId));
    return repository.add(customer);
  }

  @Override
  public Customer get(CustomerId customerId) {
    return repository
        .findById(customerId)
        .orElseThrow(() -> new CustomerNotFoundException(customerId));
  }

  @Override
  public Page<Customer> list(PageRequest pageRequest) {
    return repository.findAll(pageRequest);
  }

  @Override
  public Customer update(CustomerId customerId, CustomerData data, VersionCondition condition) {
    return change(
        customerId,
        condition,
        customer ->
            customer.changeData(
                data.firstName(), data.paternalLastName(), data.maternalLastName(), data.email()));
  }

  @Override
  public void delete(CustomerId customerId) {
    if (!repository.delete(customerId)) {
      throw new CustomerNotFoundException(customerId);
    }
  }

  @Override
  public ShippingAddress addShippingAddress(CustomerId customerId, ShippingAddressData data) {
    ShippingAddress address = data.toShippingAddress(addressIds.get());
    return change(
            customerId, VersionCondition.any(), customer -> customer.addShippingAddress(address))
        .shippingAddress(address.addressId());
  }

  @Override
  public List<ShippingAddress> listShippingAddresses(CustomerId customerId) {
    return get(customerId).shippingAddresses();
  }

  @Override
  public ShippingAddress getShippingAddress(CustomerId customerId, UUID addressId) {
    return get(customerId).shippingAddress(addressId);
  }

  @Override
  public ShippingAddress updateShippingAddress(
      CustomerId customerId, UUID addressId, ShippingAddressData data) {
    ShippingAddress address = data.toShippingAddress(addressId);
    return change(
            customerId,
            VersionCondition.any(),
            customer -> customer.replaceShippingAddress(address))
        .shippingAddress(addressId);
  }

  @Override
  public void deleteShippingAddress(CustomerId customerId, UUID addressId) {
    change(
        customerId, VersionCondition.any(), customer -> customer.removeShippingAddress(addressId));
  }

  @Override
  public Page<OrderView> listOrders(CustomerId customerId, PageRequest pageRequest) {
    if (!repository.exists(customerId)) {
      throw new CustomerNotFoundException(customerId);
    }
    return orders.listByCustomer(customerId, pageRequest);
  }

  @Override
  public int refreshOrders() {
    return repository.replaceOrders(orders.orderNumbersByCustomer());
  }

  private Customer change(
      CustomerId customerId, VersionCondition condition, Consumer<Customer> change) {
    for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
      Customer customer = get(customerId);
      if (!condition.isMetBy(customer.version())) {
        throw new CustomerChangedException(customerId, customer.version());
      }
      change.accept(customer);
      try {
        return repository.update(customer);
      } catch (VersionConflictException conflict) {
        // Otro cambio se guardó primero: el siguiente intento parte del cliente como quedó.
      }
    }
    throw new ConcurrentUpdateException(customerId, MAX_ATTEMPTS);
  }
}
