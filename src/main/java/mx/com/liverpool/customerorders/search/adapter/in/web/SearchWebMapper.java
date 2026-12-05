package mx.com.liverpool.customerorders.search.adapter.in.web;

import java.util.List;
import mx.com.liverpool.customerorders.contract.model.ItemSearchResponseDto;
import mx.com.liverpool.customerorders.contract.model.ItemSearchResultDto;
import mx.com.liverpool.customerorders.contract.model.OrderSearchResponseDto;
import mx.com.liverpool.customerorders.contract.model.OrderSummaryDto;
import mx.com.liverpool.customerorders.contract.model.SalesChannelDto;
import mx.com.liverpool.customerorders.search.domain.SearchableItem;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;

/**
 * Traduce los resultados de Búsqueda a los DTOs generados del contrato.
 *
 * <p>La fecha estimada de entrega sale en {@code orderStatus}, el nombre del examen (ADR-0005).
 * El canal de venta se traduce igual que en Pedidos, pero con código propio: el adaptador web de
 * un módulo no usa el de otro (ADR-0002).
 */
final class SearchWebMapper {

  private SearchWebMapper() {}

  static OrderSearchResponseDto toOrderResponse(List<SearchableOrder> orders) {
    return new OrderSearchResponseDto()
        .results(orders.stream().map(SearchWebMapper::toDto).toList());
  }

  static ItemSearchResponseDto toItemResponse(List<SearchableItem> items) {
    return new ItemSearchResponseDto()
        .results(items.stream().map(SearchWebMapper::toDto).toList());
  }

  static OrderSummaryDto toDto(SearchableOrder order) {
    return new OrderSummaryDto()
        .orderRef(order.orderNumber().value())
        .userId(order.customerId().value())
        .salesChannel(toDto(order.salesChannel()))
        .orderStatus(order.estimatedDeliveryDate())
        .storeName(order.storeName());
  }

  static ItemSearchResultDto toDto(SearchableItem item) {
    return new ItemSearchResultDto()
        .itemId(item.itemId())
        .skuId(item.skuId())
        .displayName(item.displayName())
        .quantity(item.quantity())
        .deliveryStatus(item.deliveryStatus())
        .orderRef(item.orderNumber().value());
  }

  static SalesChannelDto toDto(SalesChannel salesChannel) {
    return switch (salesChannel) {
      case ONLINE -> SalesChannelDto.ONLINE;
      case PHYSICAL_STORE -> SalesChannelDto.PHYSICAL;
    };
  }
}
