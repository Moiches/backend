package mx.com.liverpool.customerorders.customer.adapter.in.web;

import mx.com.liverpool.customerorders.contract.model.CustomerCreateRequestDto;
import mx.com.liverpool.customerorders.contract.model.CustomerDto;
import mx.com.liverpool.customerorders.contract.model.CustomerPageDto;
import mx.com.liverpool.customerorders.contract.model.CustomerUpdateRequestDto;
import mx.com.liverpool.customerorders.contract.model.OrderDto;
import mx.com.liverpool.customerorders.contract.model.OrderItemDto;
import mx.com.liverpool.customerorders.contract.model.OrderPageDto;
import mx.com.liverpool.customerorders.contract.model.SalesChannelDto;
import mx.com.liverpool.customerorders.contract.model.ShippingAddressDto;
import mx.com.liverpool.customerorders.contract.model.ShippingAddressRequestDto;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerData;
import mx.com.liverpool.customerorders.customer.application.port.in.ShippingAddressData;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.Email;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddress;
import mx.com.liverpool.customerorders.order.application.port.in.OrderItemView;
import mx.com.liverpool.customerorders.order.application.port.in.OrderView;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;

/**
 * Traduce entre los DTOs generados del contrato y los tipos del módulo de Clientes.
 *
 * <p>Los pedidos de un cliente salen con la misma forma que en
 * {@code GET /api/v1/orders/{orderRef}}, pero esta traducción es propia: el adaptador web de un
 * módulo no usa el de otro (ADR-0002).
 */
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

  static OrderDto toDto(OrderView order) {
    return new OrderDto()
        .orderRef(order.orderNumber().value())
        .userId(order.customerId().value())
        .salesChannel(toDto(order.salesChannel()))
        .orderStatus(order.estimatedDeliveryDate())
        .storeName(order.storeName())
        .items(order.items().stream().map(CustomerWebMapper::toDto).toList());
  }

  static OrderItemDto toDto(OrderItemView item) {
    return new OrderItemDto()
        .itemId(item.itemId())
        .skuId(item.skuId())
        .quantity(item.quantity())
        .displayName(item.displayName())
        .deliveryStatus(item.deliveryStatus())
        .detailAvailable(item.detailAvailable());
  }

  static SalesChannelDto toDto(SalesChannel salesChannel) {
    return switch (salesChannel) {
      case ONLINE -> SalesChannelDto.ONLINE;
      case PHYSICAL_STORE -> SalesChannelDto.PHYSICAL;
    };
  }

  static OrderPageDto toOrderPageDto(Page<OrderView> page) {
    return new OrderPageDto()
        .content(page.content().stream().map(CustomerWebMapper::toDto).toList())
        .page(page.request().page())
        .size(page.request().size())
        .totalElements(page.totalElements())
        .totalPages(page.totalPages());
  }
}
