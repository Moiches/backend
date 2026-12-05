package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import mx.com.liverpool.customerorders.order.domain.DeliveryStatus;
import mx.com.liverpool.customerorders.order.domain.EstimatedDeliveryDate;
import mx.com.liverpool.customerorders.order.domain.ItemDetail;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.order.domain.OrderItem;
import mx.com.liverpool.customerorders.order.domain.OrderItemId;
import mx.com.liverpool.customerorders.order.domain.Store;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import mx.com.liverpool.customerorders.shared.domain.Texts;

/**
 * Traduce los registros de {@code /pedidos} y {@code /items} a pedidos del dominio (ADR-0001).
 *
 * <p>Reglas para los datos sucios:
 *
 * <ul>
 *   <li>Un pedido sin {@code orderRef}, {@code userId}, canal o tienda válidos se omite. Si dos
 *       pedidos traen el mismo {@code orderRef}, se conserva el primero.
 *   <li>Una fecha inválida o ausente deja al pedido sin fecha estimada de entrega.
 *   <li>Los espacios repetidos se reducen a uno; las erratas del sistema de pedidos no se tocan.
 *   <li>Un artículo sin detalle se conserva con su código y su SKU.
 *   <li>Un detalle con datos inválidos se omite, y su artículo queda sin detalle.
 * </ul>
 *
 * <p>Los textos se leen sin los espacios de los extremos, y los números como texto: un
 * {@code orderRef} numérico vale igual que uno entre comillas.
 */
final class OrderTranslator {

  private static final String ORDER_REF = "orderRef";
  private static final String USER_ID = "userId";
  private static final String CHANNEL = "canal";
  private static final String ESTIMATED_DELIVERY_DATE = "orderStatus";
  private static final String STORE_NAME = "storeName";
  private static final String ITEMS = "items";
  private static final String ITEM_ID = "itemId";
  private static final String SKU_ID = "skuId";
  private static final String QUANTITY = "quantity";
  private static final String DISPLAY_NAME = "displayName";
  private static final String DELIVERY_STATUS = "deliveryStatus";

  /**
   * Traduce una descarga completa.
   *
   * @param orderRecords los registros de {@code /pedidos}
   * @param itemRecords los registros de {@code /items}
   * @return los pedidos válidos y los datos sucios encontrados
   */
  Translation translate(List<JsonNode> orderRecords, List<JsonNode> itemRecords) {
    return new Session().translate(orderRecords, itemRecords);
  }

  /** El estado de una traducción: los datos sucios y los detalles ya usados. */
  private static final class Session {

    private final List<DirtyData> dirtyData = new ArrayList<>();
    private final Map<String, DescribedItem> details = new LinkedHashMap<>();
    private final Set<String> describedItemsInOrders = new HashSet<>();

    Translation translate(List<JsonNode> orderRecords, List<JsonNode> itemRecords) {
      for (int position = 0; position < itemRecords.size(); position++) {
        indexDetail(itemRecords.get(position), position);
      }
      List<Order> orders = new ArrayList<>();
      Set<OrderNumber> numbers = new HashSet<>();
      for (int position = 0; position < orderRecords.size(); position++) {
        translateOrder(orderRecords.get(position), position, numbers).ifPresent(orders::add);
      }
      details.keySet().stream()
          .filter(itemId -> !describedItemsInOrders.contains(itemId))
          .forEach(itemId -> report(DirtyDataReason.UNUSED_ITEM_DETAIL, itemLabel(itemId)));
      return new Translation(orders, orderRecords.size(), dirtyData);
    }

    private void indexDetail(JsonNode record, int position) {
      Optional<String> itemId = text(record, ITEM_ID);
      if (itemId.isEmpty()) {
        report(DirtyDataReason.INVALID_ITEM_DETAIL, "detalle en la posición " + (position + 1));
        return;
      }
      String label = itemLabel(itemId.get());
      Optional<String> displayName = text(record, DISPLAY_NAME);
      Optional<String> deliveryStatus = text(record, DELIVERY_STATUS);
      ItemDetail detail;
      try {
        detail =
            new ItemDetail(
                quantity(record),
                displayName.orElse(null),
                new DeliveryStatus(deliveryStatus.orElse(null)));
      } catch (InvalidValueException invalid) {
        report(DirtyDataReason.INVALID_ITEM_DETAIL, label + " (" + invalid.field() + ")");
        return;
      }
      if (details.containsKey(itemId.get())) {
        report(DirtyDataReason.DUPLICATE_ITEM_DETAIL, label);
        return;
      }
      reportRepeatedSpaces(label, DISPLAY_NAME, displayName.get());
      reportRepeatedSpaces(label, DELIVERY_STATUS, deliveryStatus.get());
      details.put(itemId.get(), new DescribedItem(text(record, SKU_ID).orElse(null), detail));
    }

    private Optional<Order> translateOrder(
        JsonNode record, int position, Set<OrderNumber> numbers) {
      Optional<OrderNumber> number = text(record, ORDER_REF).flatMap(Session::orderNumber);
      if (number.isEmpty()) {
        report(DirtyDataReason.INVALID_ORDER_REF, "pedido en la posición " + (position + 1));
        return Optional.empty();
      }
      String label = "pedido " + number.get().value();
      if (!numbers.add(number.get())) {
        report(DirtyDataReason.DUPLICATE_ORDER, label);
        return Optional.empty();
      }
      Optional<CustomerId> customerId = text(record, USER_ID).flatMap(Session::customerId);
      if (customerId.isEmpty()) {
        report(DirtyDataReason.INVALID_USER_ID, label);
        return Optional.empty();
      }
      Optional<SalesChannel> salesChannel = text(record, CHANNEL).flatMap(Session::salesChannel);
      if (salesChannel.isEmpty()) {
        report(DirtyDataReason.UNKNOWN_SALES_CHANNEL, label);
        return Optional.empty();
      }
      Optional<String> storeName = text(record, STORE_NAME);
      Optional<Store> store = storeName.flatMap(Session::store);
      if (store.isEmpty()) {
        report(DirtyDataReason.INVALID_STORE, label);
        return Optional.empty();
      }
      reportRepeatedSpaces(label, STORE_NAME, storeName.get());
      return Optional.of(
          new Order(
              number.get(),
              customerId.get(),
              salesChannel.get(),
              estimatedDeliveryDate(record, label),
              store.get(),
              items(record, number.get(), label)));
    }

    private Optional<EstimatedDeliveryDate> estimatedDeliveryDate(JsonNode record, String label) {
      Optional<LocalDate> date = text(record, ESTIMATED_DELIVERY_DATE).flatMap(Session::isoDate);
      if (date.isEmpty()) {
        report(DirtyDataReason.INVALID_DATE, label);
      }
      return date.map(EstimatedDeliveryDate::new);
    }

    private List<OrderItem> items(JsonNode record, OrderNumber number, String label) {
      JsonNode references = record.get(ITEMS);
      if (references == null || !references.isArray()) {
        report(DirtyDataReason.INVALID_ITEM_REFERENCE, label + " (" + ITEMS + ")");
        return List.of();
      }
      Map<OrderItemId, OrderItem> items = new LinkedHashMap<>();
      for (JsonNode reference : references) {
        Optional<OrderItemId> itemId = value(reference).flatMap(raw -> itemId(number, raw));
        if (itemId.isEmpty()) {
          report(DirtyDataReason.INVALID_ITEM_REFERENCE, label);
        } else if (items.containsKey(itemId.get())) {
          report(DirtyDataReason.DUPLICATE_ITEM_REFERENCE, itemLabel(itemId.get().value()));
        } else {
          items.put(itemId.get(), item(itemId.get()));
        }
      }
      return List.copyOf(items.values());
    }

    private OrderItem item(OrderItemId itemId) {
      DescribedItem described = details.get(itemId.value());
      if (described == null) {
        report(DirtyDataReason.ITEM_WITHOUT_DETAIL, itemLabel(itemId.value()));
        return OrderItem.withoutDetail(itemId);
      }
      describedItemsInOrders.add(itemId.value());
      if (described.skuId() != null && !described.skuId().equals(itemId.sku().value())) {
        report(DirtyDataReason.SKU_MISMATCH, itemLabel(itemId.value()));
      }
      return OrderItem.withDetail(itemId, described.detail());
    }

    private void reportRepeatedSpaces(String label, String field, String value) {
      if (!Texts.collapseSpaces(value).equals(value)) {
        report(DirtyDataReason.REPEATED_SPACES, label + " (" + field + ")");
      }
    }

    private void report(DirtyDataReason reason, String record) {
      dirtyData.add(new DirtyData(reason, record));
    }

    private static Optional<OrderNumber> orderNumber(String value) {
      try {
        return Optional.of(new OrderNumber(value));
      } catch (InvalidValueException invalid) {
        return Optional.empty();
      }
    }

    private static Optional<CustomerId> customerId(String value) {
      try {
        return Optional.of(new CustomerId(value));
      } catch (InvalidValueException invalid) {
        return Optional.empty();
      }
    }

    private static Optional<SalesChannel> salesChannel(String value) {
      return switch (value.toLowerCase(Locale.ROOT)) {
        case "online" -> Optional.of(SalesChannel.ONLINE);
        case "physical" -> Optional.of(SalesChannel.PHYSICAL_STORE);
        default -> Optional.empty();
      };
    }

    private static Optional<Store> store(String value) {
      try {
        return Optional.of(new Store(value));
      } catch (InvalidValueException invalid) {
        return Optional.empty();
      }
    }

    private static Optional<LocalDate> isoDate(String value) {
      try {
        return Optional.of(LocalDate.parse(value));
      } catch (DateTimeParseException invalid) {
        return Optional.empty();
      }
    }

    private static Optional<OrderItemId> itemId(OrderNumber number, String value) {
      try {
        return Optional.of(OrderItemId.parse(number, value));
      } catch (InvalidValueException invalid) {
        return Optional.empty();
      }
    }

    private static int quantity(JsonNode record) {
      JsonNode node = record.get(QUANTITY);
      if (node != null && node.isIntegralNumber() && node.canConvertToInt()) {
        return node.intValue();
      }
      if (node != null && node.isTextual()) {
        try {
          return Integer.parseInt(node.asText().strip());
        } catch (NumberFormatException invalidNumber) {
          // Cae al error de abajo.
        }
      }
      throw new InvalidValueException(QUANTITY, "Debe ser un número entero.");
    }

    private static String itemLabel(String itemId) {
      return "artículo " + itemId;
    }
  }

  /**
   * Lee un campo de texto de un registro.
   *
   * @return el texto sin los espacios de los extremos, o vacío si falta, es nulo, queda en blanco
   *     o no es un valor simple
   */
  private static Optional<String> text(JsonNode record, String field) {
    return value(record.get(field));
  }

  private static Optional<String> value(JsonNode node) {
    if (node == null || node.isNull() || !node.isValueNode()) {
      return Optional.empty();
    }
    String value = node.asText().strip();
    return value.isEmpty() ? Optional.empty() : Optional.of(value);
  }

  /** El detalle de un artículo, con el SKU que el sistema de pedidos dice que tiene. */
  private record DescribedItem(String skuId, ItemDetail detail) {}
}
