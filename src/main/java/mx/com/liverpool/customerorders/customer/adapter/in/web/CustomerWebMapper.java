package mx.com.liverpool.customerorders.customer.adapter.in.web;

import mx.com.liverpool.customerorders.contract.model.CustomerCreateRequestDto;
import mx.com.liverpool.customerorders.contract.model.CustomerDto;
import mx.com.liverpool.customerorders.contract.model.CustomerPageDto;
import mx.com.liverpool.customerorders.contract.model.CustomerUpdateRequestDto;
import mx.com.liverpool.customerorders.contract.model.ShippingAddressDto;
import mx.com.liverpool.customerorders.contract.model.ShippingAddressRequestDto;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerData;
import mx.com.liverpool.customerorders.customer.application.port.in.ShippingAddressData;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.Email;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;

/** Traduce entre los DTOs generados del contrato y los tipos del módulo de Clientes. */
final class CustomerWebMapper {

  private CustomerWebMapper() {}

  static CustomerData toData(CustomerCreateRequestDto request) {
    return new CustomerData(
        request.getFirstName(),
        request.getPaternalLastName(),
        request.getMaternalLastName(),
        new Email(request.getEmail()));
  }

  static CustomerData toData(CustomerUpdateRequestDto request) {
    return new CustomerData(
        request.getFirstName(),
        request.getPaternalLastName(),
        request.getMaternalLastName(),
        new Email(request.getEmail()));
  }

  static ShippingAddressData toData(ShippingAddressRequestDto request) {
    return new ShippingAddressData(
        request.getStreet(),
        request.getExteriorNumber(),
        request.getInteriorNumber(),
        request.getNeighborhood(),
        request.getPostalCode(),
        request.getMunicipality(),
        request.getCity(),
        request.getState(),
        request.getReferences(),
        Boolean.TRUE.equals(request.getIsDefault()));
  }

  static CustomerDto toDto(Customer customer) {
    return new CustomerDto()
        .userId(customer.id().value())
        .firstName(customer.firstName())
        .paternalLastName(customer.paternalLastName())
        .maternalLastName(customer.maternalLastName())
        .email(customer.email().value())
        .addresses(customer.shippingAddresses().stream().map(CustomerWebMapper::toDto).toList())
        .orders(customer.orders().stream().map(OrderNumber::value).toList());
  }

  static ShippingAddressDto toDto(ShippingAddress address) {
    return new ShippingAddressDto()
        .addressId(address.addressId())
        .street(address.street())
        .exteriorNumber(address.exteriorNumber())
        .interiorNumber(address.interiorNumber())
        .neighborhood(address.neighborhood())
        .postalCode(address.postalCode())
        .municipality(address.municipality())
        .city(address.city())
        .state(address.state())
        .references(address.references())
        .isDefault(address.isDefault());
  }

  static CustomerPageDto toDto(Page<Customer> page) {
    return new CustomerPageDto()
        .content(page.content().stream().map(CustomerWebMapper::toDto).toList())
        .page(page.request().page())
        .size(page.request().size())
        .totalElements(page.totalElements())
        .totalPages(page.totalPages());
  }
}
