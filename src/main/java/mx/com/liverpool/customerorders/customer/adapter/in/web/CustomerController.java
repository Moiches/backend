package mx.com.liverpool.customerorders.customer.adapter.in.web;

import java.net.URI;
import mx.com.liverpool.customerorders.contract.CustomersApi;
import mx.com.liverpool.customerorders.contract.model.CustomerCreateRequestDto;
import mx.com.liverpool.customerorders.contract.model.CustomerDto;
import mx.com.liverpool.customerorders.contract.model.CustomerPageDto;
import mx.com.liverpool.customerorders.contract.model.CustomerUpdateRequestDto;
import mx.com.liverpool.customerorders.contract.model.OrderPageDto;
import mx.com.liverpool.customerorders.customer.application.port.in.ListCustomerOrders;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageCustomers;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Atiende {@code /api/v1/customers}: alta, consulta, cambio y borrado de clientes, y la lista de
 * los pedidos de cada uno.
 *
 * <p>Las rutas y las validaciones de entrada vienen de la interfaz generada del contrato. Las
 * respuestas con un cliente llevan su versión en el encabezado {@code ETag}.
 */
@RestController
public class CustomerController implements CustomersApi {

  private final ManageCustomers customers;
  private final ListCustomerOrders customerOrders;

  /**
   * Crea el controlador.
   *
   * @param customers los casos de uso de clientes
   * @param customerOrders el caso de uso que lista los pedidos de un cliente
   */
  public CustomerController(ManageCustomers customers, ListCustomerOrders customerOrders) {
    this.customers = customers;
    this.customerOrders = customerOrders;
  }

  @Override
  public ResponseEntity<CustomerDto> createCustomer(CustomerCreateRequestDto request) {
    CustomerId customerId = new CustomerId(request.getUserId());
    Customer customer = customers.register(customerId, CustomerWebMapper.toData(request));
    URI location =
        UriComponentsBuilder.fromPath(CustomersApi.PATH_GET_CUSTOMER)
            .buildAndExpand(customerId.value())
            .encode()
            .toUri();
    return ResponseEntity.created(location)
        .eTag(EntityTags.of(customer))
        .body(CustomerWebMapper.toDto(customer));
  }

  @Override
  public ResponseEntity<CustomerPageDto> listCustomers(Integer page, Integer size) {
    PageRequest pageRequest = new PageRequest(page, size);
    return ResponseEntity.ok(CustomerWebMapper.toDto(customers.list(pageRequest)));
  }

  @Override
  public ResponseEntity<CustomerDto> getCustomer(String userId) {
    Customer customer = customers.get(new CustomerId(userId));
    return ResponseEntity.ok()
        .eTag(EntityTags.of(customer))
        .body(CustomerWebMapper.toDto(customer));
  }

  @Override
  public ResponseEntity<CustomerDto> updateCustomer(
      String userId, CustomerUpdateRequestDto request, @Nullable String ifMatch) {
    Customer customer =
        customers.update(
            new CustomerId(userId),
            CustomerWebMapper.toData(request),
            EntityTags.versionCondition(ifMatch));
    return ResponseEntity.ok()
        .eTag(EntityTags.of(customer))
        .body(CustomerWebMapper.toDto(customer));
  }

  @Override
  public ResponseEntity<Void> deleteCustomer(String userId) {
    customers.delete(new CustomerId(userId));
    return ResponseEntity.noContent().build();
  }

  @Override
  public ResponseEntity<OrderPageDto> listCustomerOrders(
      String userId, Integer page, Integer size) {
    PageRequest pageRequest = new PageRequest(page, size);
    return ResponseEntity.ok(
        CustomerWebMapper.toOrderPageDto(
            customerOrders.listOrders(new CustomerId(userId), pageRequest)));
  }
}
