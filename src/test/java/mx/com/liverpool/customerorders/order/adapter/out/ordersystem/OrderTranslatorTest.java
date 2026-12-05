package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import static mx.com.liverpool.customerorders.order.OrderFixtures.MARIA;
import static mx.com.liverpool.customerorders.order.OrderFixtures.SINGLE_ITEM;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITHOUT_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITH_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.ofNonUuidCustomer;
import static mx.com.liverpool.customerorders.order.OrderFixtures.physicalStore;
import static mx.com.liverpool.customerorders.order.OrderFixtures.singleItem;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withDetail;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withoutDetail;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.DUPLICATE_ITEM_DETAIL;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.DUPLICATE_ITEM_REFERENCE;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.DUPLICATE_ORDER;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.INVALID_DATE;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.INVALID_ITEM_DETAIL;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.INVALID_ITEM_REFERENCE;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.INVALID_ORDER_REF;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.INVALID_STORE;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.INVALID_USER_ID;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.ITEM_WITHOUT_DETAIL;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.REPEATED_SPACES;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.SKU_MISMATCH;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.UNKNOWN_SALES_CHANNEL;
import static mx.com.liverpool.customerorders.order.adapter.out.ordersystem.DirtyDataReason.UNUSED_ITEM_DETAIL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import mx.com.liverpool.customerorders.order.RealOrderRecords;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.order.domain.ItemDetail;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.order.domain.OrderItem;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * La capa anticorrupción con los registros reales del sistema de pedidos y con variantes sucias
 * de ellos.
 */
class OrderTranslatorTest {

  private static final String FIRST_ORDER = "pedido 3010091676";
  private static final String FIRST_ITEM = "artículo 3010091676-1132351437";

  private final OrderTranslator translator = new OrderTranslator();

  @Test
  void translatesTheRealDownload() {
    Translation translation = translateRealRecords();

    assertThat(translation.ordersReceived()).isEqualTo(8);
    assertThat(translation.orders()).hasSize(8);
    assertThat(translation.skipped()).isZero();
    assertThat(translation.dirtyData())
        .containsExactly(
            new DirtyData(REPEATED_SPACES, "pedido 3010091676 (storeName)"),
            new DirtyData(REPEATED_SPACES, "pedido 30100916760987 (storeName)"),
            new DirtyData(ITEM_WITHOUT_DETAIL, "artículo 30100916760987-1132351437"),
            new DirtyData(ITEM_WITHOUT_DETAIL, "artículo 30100916760987-1179743767"),
            new DirtyData(ITEM_WITHOUT_DETAIL, "artículo 632005897-749826482"));
  }

  @Test
  void buildsTheSameOrdersAsTheFixtures() {
    assertThat(translateRealRecords().orders())
        .contains(
            withDetail(), withoutDetail(), singleItem(), physicalStore(), ofNonUuidCustomer());
  }

  @Test
  void mariaHasThreeOrdersAndTwoHaveItemsWithoutDetail() {
    assertThat(translateRealRecords().orders())
        .filteredOn(order -> order.customerId().equals(MARIA))
        .extracting(Order::number, Order::itemsWithoutDetail)
        .containsExactly(tuple(WITH_DETAIL, 0), tuple(WITHOUT_DETAIL, 2), tuple(SINGLE_ITEM, 1));
  }

  @Test
  void keepsTheTyposOfTheOrderSystem() {
    List<String> names =
        translateRealRecords().orders().stream()
            .flatMap(order -> order.items().stream())
            .flatMap(item -> item.detail().stream())
            .map(ItemDetail::displayName)
            .toList();

    assertThat(names)
        .contains("Zelda: Breathe of the Wild", "Playera cabellero Levi´s", "Celula iPhone 14");
  }

  @Test
  void deliversTheTranslationAsDownloadedOrders() {
    Translation translation = translateRealRecords();

    DownloadedOrders downloaded = translation.toDownloadedOrders();

    assertThat(downloaded.orders()).isEqualTo(translation.orders());
    assertThat(downloaded.ordersReceived()).isEqualTo(8);
    assertThat(downloaded.skipped()).isZero();
  }

  @Test
  void translatesAnEmptyDownload() {
    Translation translation = translator.translate(List.of(), List.of());

    assertThat(translation.orders()).isEmpty();
    assertThat(translation.ordersReceived()).isZero();
    assertThat(translation.dirtyData()).isEmpty();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dirtyOrders")
  void handlesEachKindOfDirtyOrder(DirtyCase dirty) {
    List<JsonNode> orders = RealOrderRecords.orders();
    dirty.change().accept((ObjectNode) orders.get(0));

    Translation translation = translator.translate(orders, RealOrderRecords.items());

    assertThat(translation.dirtyData()).contains(dirty.expected());
    assertThat(translation.orders().stream().anyMatch(order -> order.number().equals(WITH_DETAIL)))
        .isEqualTo(dirty.kept());
    assertThat(translation.skipped()).isEqualTo(dirty.kept() ? 0 : 1);
    assertThat(translation.ordersReceived()).isEqualTo(8);
  }

  static Stream<DirtyCase> dirtyOrders() {
    String firstPosition = "pedido en la posición 1";
    return Stream.of(
        skipped("sin orderRef", o -> o.remove("orderRef"), INVALID_ORDER_REF, firstPosition),
        skipped(
            "orderRef con un espacio",
            o -> o.put("orderRef", "3010 091676"),
            INVALID_ORDER_REF,
            firstPosition),
        skipped(
            "orderRef que es una lista",
            o -> o.putArray("orderRef").add("3010091676"),
            INVALID_ORDER_REF,
            firstPosition),
        skipped("sin userId", o -> o.remove("userId"), INVALID_USER_ID, FIRST_ORDER),
        skipped("userId en blanco", o -> o.put("userId", " "), INVALID_USER_ID, FIRST_ORDER),
        skipped(
            "canal desconocido",
            o -> o.put("canal", "telefono"),
            UNKNOWN_SALES_CHANNEL,
            FIRST_ORDER),
        skipped("canal nulo", o -> o.putNull("canal"), UNKNOWN_SALES_CHANNEL, FIRST_ORDER),
        skipped("sin tienda", o -> o.remove("storeName"), INVALID_STORE, FIRST_ORDER),
        skipped(
            "tienda de 201 caracteres",
            o -> o.put("storeName", "L".repeat(201)),
            INVALID_STORE,
            FIRST_ORDER),
        kept(
            "fecha imposible",
            o -> o.put("orderStatus", "2025-02-30"),
            INVALID_DATE,
            FIRST_ORDER),
        kept(
            "fecha en dd/mm/aaaa",
            o -> o.put("orderStatus", "06/12/2025"),
            INVALID_DATE,
            FIRST_ORDER),
        kept("sin fecha", o -> o.remove("orderStatus"), INVALID_DATE, FIRST_ORDER),
        kept(
            "tienda con tabulador",
            o -> o.put("storeName", "Liverpool\tPerisur"),
            REPEATED_SPACES,
            FIRST_ORDER + " (storeName)"),
        kept(
            "artículo de otro pedido",
            o -> o.putArray("items").add("632005897-749826482"),
            INVALID_ITEM_REFERENCE,
            FIRST_ORDER),
        kept(
            "artículo sin SKU",
            o -> o.putArray("items").add("3010091676-"),
            INVALID_ITEM_REFERENCE,
            FIRST_ORDER),
        kept(
            "artículo que es un objeto",
            o -> o.putArray("items").addObject(),
            INVALID_ITEM_REFERENCE,
            FIRST_ORDER),
        kept(
            "items que no es una lista",
            o -> o.put("items", "3010091676-1132351437"),
            INVALID_ITEM_REFERENCE,
            FIRST_ORDER + " (items)"),
        kept(
            "artículo repetido",
            o -> ((ArrayNode) o.get("items")).add("3010091676-1132351437"),
            DUPLICATE_ITEM_REFERENCE,
            FIRST_ITEM));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dirtyItemDetails")
  void handlesEachKindOfDirtyItemDetail(DirtyCase dirty) {
    List<JsonNode> items = RealOrderRecords.items();
    dirty.change().accept((ObjectNode) items.get(0));

    Translation translation = translator.translate(RealOrderRecords.orders(), items);

    assertThat(translation.dirtyData()).contains(dirty.expected());
    OrderItem item = orderNumbered(translation, WITH_DETAIL).items().get(0);
    assertThat(item.detail().isPresent()).isEqualTo(dirty.kept());
    assertThat(translation.skipped()).isEqualTo(dirty.kept() ? 0 : 1);
  }

  static Stream<DirtyCase> dirtyItemDetails() {
    return Stream.of(
        skipped(
            "sin itemId",
            d -> d.remove("itemId"),
            INVALID_ITEM_DETAIL,
            "detalle en la posición 1"),
        skipped(
            "cantidad 0",
            d -> d.put("quantity", 0),
            INVALID_ITEM_DETAIL,
            FIRST_ITEM + " (quantity)"),
        skipped(
            "cantidad con decimales",
            d -> d.put("quantity", 1.5),
            INVALID_ITEM_DETAIL,
            FIRST_ITEM + " (quantity)"),
        skipped(
            "cantidad en letra",
            d -> d.put("quantity", "tres"),
            INVALID_ITEM_DETAIL,
            FIRST_ITEM + " (quantity)"),
        skipped(
            "sin nombre",
            d -> d.remove("displayName"),
            INVALID_ITEM_DETAIL,
            FIRST_ITEM + " (displayName)"),
        skipped(
            "estado de entrega nulo",
            d -> d.putNull("deliveryStatus"),
            INVALID_ITEM_DETAIL,
            FIRST_ITEM + " (deliveryStatus)"),
        kept("skuId distinto al del itemId", d -> d.put("skuId", "999"), SKU_MISMATCH, FIRST_ITEM),
        kept(
            "nombre con doble espacio",
            d -> d.put("displayName", "Pantalón  Levi´s"),
            REPEATED_SPACES,
            FIRST_ITEM + " (displayName)"));
  }

  @Test
  void acceptsHarmlessVariantsOfTheFields() {
    List<JsonNode> orders = RealOrderRecords.orders();
    ObjectNode first = (ObjectNode) orders.get(0);
    first.put("orderRef", 3010091676L);
    first.put("canal", " ONLINE ");
    first.put("userId", " 75c97531-abf5-4524-8107-90aa48d08efc ");
    List<JsonNode> items = RealOrderRecords.items();
    ((ObjectNode) items.get(0)).put("quantity", "3");

    Translation translation = translator.translate(orders, items);

    assertThat(translation.orders()).contains(withDetail());
    assertThat(translation.dirtyData()).hasSize(5);
  }

  @Test
  void anOrderWithAnInvalidDateHasNoEstimatedDeliveryDate() {
    List<JsonNode> orders = RealOrderRecords.orders();
    ((ObjectNode) orders.get(0)).put("orderStatus", "pronto");

    Translation translation = translator.translate(orders, RealOrderRecords.items());

    Order order = orderNumbered(translation, WITH_DETAIL);
    assertThat(order.estimatedDeliveryDate()).isEmpty();
    assertThat(order.items()).isEqualTo(withDetail().items());
  }

  @Test
  void keepsTheFirstOfTwoOrdersWithTheSameNumber() {
    List<JsonNode> orders = RealOrderRecords.orders();
    ObjectNode repeated = orders.get(0).deepCopy();
    repeated.put("storeName", "Liverpool Perisur");
    orders.add(repeated);

    Translation translation = translator.translate(orders, RealOrderRecords.items());

    assertThat(translation.dirtyData()).contains(new DirtyData(DUPLICATE_ORDER, FIRST_ORDER));
    assertThat(translation.orders()).hasSize(8).contains(withDetail());
    assertThat(translation.skipped()).isOne();
    assertThat(translation.ordersReceived()).isEqualTo(9);
  }

  @Test
  void keepsTheFirstOfTwoDetailsOfTheSameItem() {
    List<JsonNode> items = RealOrderRecords.items();
    ObjectNode repeated = items.get(0).deepCopy();
    repeated.put("quantity", 9);
    items.add(repeated);

    Translation translation = translator.translate(RealOrderRecords.orders(), items);

    assertThat(translation.dirtyData()).contains(new DirtyData(DUPLICATE_ITEM_DETAIL, FIRST_ITEM));
    assertThat(translation.orders()).contains(withDetail());
    assertThat(translation.skipped()).isOne();
  }

  @Test
  void reportsDetailsThatNoOrderMentions() {
    List<JsonNode> orders = RealOrderRecords.orders();
    orders.remove(0);

    Translation translation = translator.translate(orders, RealOrderRecords.items());

    assertThat(translation.dirtyData())
        .contains(
            new DirtyData(UNUSED_ITEM_DETAIL, FIRST_ITEM),
            new DirtyData(UNUSED_ITEM_DETAIL, "artículo 3010091676-1179743767"));
    assertThat(translation.skipped()).isZero();
  }

  @Test
  void skipsRecordsThatAreNotObjects() {
    List<JsonNode> orders = RealOrderRecords.orders();
    orders.add(TextNode.valueOf("3010091676"));
    List<JsonNode> items = RealOrderRecords.items();
    items.add(NullNode.getInstance());

    Translation translation = translator.translate(orders, items);

    assertThat(translation.dirtyData())
        .contains(
            new DirtyData(INVALID_ORDER_REF, "pedido en la posición 9"),
            new DirtyData(INVALID_ITEM_DETAIL, "detalle en la posición 12"));
    assertThat(translation.orders()).hasSize(8);
    assertThat(translation.skipped()).isEqualTo(2);
  }

  private Translation translateRealRecords() {
    return translator.translate(RealOrderRecords.orders(), RealOrderRecords.items());
  }

  private static Order orderNumbered(Translation translation, OrderNumber number) {
    return translation.orders().stream()
        .filter(order -> order.number().equals(number))
        .findFirst()
        .orElseThrow();
  }

  private static DirtyCase skipped(
      String description, Consumer<ObjectNode> change, DirtyDataReason reason, String record) {
    return new DirtyCase(description, change, new DirtyData(reason, record), false);
  }

  private static DirtyCase kept(
      String description, Consumer<ObjectNode> change, DirtyDataReason reason, String record) {
    return new DirtyCase(description, change, new DirtyData(reason, record), true);
  }

  /**
   * Un registro real ensuciado de una forma, y lo que la capa anticorrupción debe hacer con él.
   *
   * @param description qué se ensució, para el nombre de la prueba
   * @param change cómo se ensucia el registro
   * @param expected el dato sucio que se debe reportar
   * @param kept si el registro se conserva
   */
  record DirtyCase(
      String description, Consumer<ObjectNode> change, DirtyData expected, boolean kept) {

    @Override
    public String toString() {
      return description;
    }
  }
}
