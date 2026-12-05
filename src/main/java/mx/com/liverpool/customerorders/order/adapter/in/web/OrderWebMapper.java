package mx.com.liverpool.customerorders.order.adapter.in.web;

import java.time.ZoneOffset;
import mx.com.liverpool.customerorders.contract.model.OrderDto;
import mx.com.liverpool.customerorders.contract.model.OrderItemDto;
import mx.com.liverpool.customerorders.contract.model.SalesChannelDto;
import mx.com.liverpool.customerorders.contract.model.SyncRunDto;
import mx.com.liverpool.customerorders.order.application.port.in.OrderItemView;
import mx.com.liverpool.customerorders.order.application.port.in.OrderView;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;

/**
 * Traduce las vistas de Pedidos a los DTOs generados del contrato.
 *
 * <p>La fecha estimada de entrega sale en {@code orderStatus}, el nombre del examen (ADR-0005), y
 * los instantes de una sincronización, en UTC.
 */
final class OrderWebMapper {

  private OrderWebMapper() {}

  static OrderDto toDto(OrderView order) {
    return new OrderDto()
        .orderRef(order.orderNumber().value())
        .userId(order.customerId().value())
        .salesChannel(toDto(order.salesChannel()))
        .orderStatus(order.estimatedDeliveryDate())
        .storeName(order.storeName())
        .items(order.items().stream().map(OrderWebMapper::toDto).toList());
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

  static SyncRunDto toDto(SyncRun run) {
    return new SyncRunDto()
        .startedAt(run.startedAt().atOffset(ZoneOffset.UTC))
        .finishedAt(run.finishedAt().atOffset(ZoneOffset.UTC))
        .ordersReceived(run.ordersReceived())
        .inserted(run.inserted())
        .updated(run.updated())
        .deleted(run.deleted())
        .skipped(run.skipped())
        .itemsWithoutDetail(run.itemsWithoutDetail());
  }
}
