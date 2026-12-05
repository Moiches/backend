package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import static mx.com.liverpool.customerorders.order.OrderFixtures.MARIA;
import static mx.com.liverpool.customerorders.order.OrderFixtures.PHYSICAL_STORE;
import static mx.com.liverpool.customerorders.order.OrderFixtures.SINGLE_ITEM;
import static mx.com.liverpool.customerorders.order.OrderFixtures.TOLUCA_CUSTOMER;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITH_DETAIL;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import mx.com.liverpool.customerorders.RunningApplication;
import mx.com.liverpool.customerorders.search.application.port.out.ProjectionChanges;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import mx.com.liverpool.customerorders.search.domain.SearchableItem;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

/**
 * La proyección de búsqueda contra MongoDB Atlas Local: los índices que crea la aplicación al
 * arrancar, el reemplazo de la proyección y las búsquedas con todos sus campos, su orden y su
 * límite.
 *
 * <p>Cada prueba empieza con la proyección vacía y, antes de buscar, espera a que MongoDB Search
 * alcance lo que escribió.
 */
@RunningApplication
class MongoSearchProjectionIT {

  private static final SearchableOrder SANTA_FE =
      new SearchableOrder(
          WITH_DETAIL, MARIA, SalesChannel.ONLINE, LocalDate.of(2025, 12, 6), "L SANTA FE");

  private static final SearchableOrder UNDATED =
      new SearchableOrder(SINGLE_ITEM, MARIA, SalesChannel.ONLINE, null, "Monterrey Centro");

  private static final SearchableOrder TOLUCA =
      new SearchableOrder(
          PHYSICAL_STORE,
          TOLUCA_CUSTOMER,
          SalesChannel.PHYSICAL_STORE,
          LocalDate.of(2025, 12, 8),
          "Liverpool Galerías Toluca");

  private static final SearchableItem PANTALON =
      item(WITH_DETAIL, "1132351437", 3, "Pantalón Levi´s");

  private static final SearchableItem XBOX =
      item(PHYSICAL_STORE, "1171500610", 2, "Control Xbox one");

  @Autowired
  private MongoSearchProjection projection;

  @Autowired
  private MongoTemplate mongoTemplate;

  @BeforeEach
  void startWithAnEmptyProjection() {
    mongoTemplate.remove(new Query(), MongoSearchProjection.ORDERS_COLLECTION);
    mongoTemplate.remove(new Query(), MongoSearchProjection.ITEMS_COLLECTION);
  }

  @Test
  void theApplicationCreatesTheSearchIndexesAtStartup() {
    assertThat(searchIndexes())
        .allSatisfy(
            index -> {
              Document current = describe(index);
              Object definition = current.get("latestDefinition");
              assertThat(current.getBoolean("queryable")).isTrue();
              assertThat(SearchIndexes.contains(index.definition(), definition))
                  .as("la definición vigente de %s contiene la del JSON", index.name())
                  .isTrue();
            });
  }

  @Test
  void creatingTheIndexesAgainLeavesThemAsTheyAre() {
    List<Object> versions = latestVersions();

    projection.createIndexes();

    assertThat(latestVersions()).isEqualTo(versions);
  }

  @Test
  void countsWhatEachReplacementWritesAndDeletes() {
    ProjectionChanges first =
        projection.replaceAll(List.of(SANTA_FE, UNDATED), List.of(PANTALON, XBOX));
    SearchableOrder moved =
        new SearchableOrder(
            SINGLE_ITEM, MARIA, SalesChannel.ONLINE, null, "Liverpool Insurgentes");

    ProjectionChanges second =
        projection.replaceAll(List.of(SANTA_FE, moved, TOLUCA), List.of(PANTALON));

    assertThat(first).isEqualTo(new ProjectionChanges(4, 0));
    // Cambia la tienda de 632005897, llega 20251216366900020031 y se va el control de Xbox.
    assertThat(second).isEqualTo(new ProjectionChanges(2, 1));
  }

  @Test
  void replacingWithTheSameProjectionWritesNothing() {
    List<SearchableOrder> orders = List.of(SANTA_FE, UNDATED, TOLUCA);
    List<SearchableItem> items = List.of(PANTALON, XBOX);
    projection.replaceAll(orders, items);

    assertThat(projection.replaceAll(orders, items)).isEqualTo(new ProjectionChanges(0, 0));
  }

  @Test
  void findsOrdersWithEveryField() {
    projection.replaceAll(List.of(SANTA_FE, UNDATED, TOLUCA), List.of());
    SearchIndexCatchUp.awaitIndexes(mongoTemplate);

    assertThat(projection.findOrders(OrderSearch.of("3010091676", null, null, null)))
        .containsExactly(SANTA_FE);
    assertThat(projection.findOrders(OrderSearch.of("632005897", null, null, null)))
        .containsExactly(UNDATED);
    assertThat(projection.findOrders(OrderSearch.of(null, null, "toluca", null)))
        .containsExactly(TOLUCA);
  }

  @Test
  void findsItemsWithEveryField() {
    projection.replaceAll(List.of(), List.of(PANTALON, XBOX));
    SearchIndexCatchUp.awaitIndexes(mongoTemplate);

    assertThat(projection.findItems(ItemSearch.of("pantalon", null))).containsExactly(PANTALON);
    assertThat(projection.findItems(ItemSearch.of("xbox", null))).containsExactly(XBOX);
  }

  @Test
  void breaksTiesByOrderNumberAndItemCodeAndStopsAtTheLimit() {
    SearchableItem glasses250 = item(WITH_DETAIL, "1179743767", 4, "Vasos cristal 250ml");
    SearchableItem glasses350 = item(WITH_DETAIL, "1179743700", 2, "Vasos cristal 350ml");
    SearchableItem glassesToluca = item(PHYSICAL_STORE, "1179743799", 1, "Vasos cristal 500ml");
    projection.replaceAll(List.of(), List.of(glasses250, glasses350, glassesToluca));
    SearchIndexCatchUp.awaitIndexes(mongoTemplate);

    // Las tres son prefijo de una palabra; como texto, 20251216366900020031 va antes que
    // 3010091676, y dentro del mismo pedido decide el código de artículo.
    assertThat(projection.findItems(ItemSearch.of("vasos", null)))
        .containsExactly(glassesToluca, glasses350, glasses250);
    assertThat(projection.findItems(ItemSearch.of("vasos", 2)))
        .containsExactly(glassesToluca, glasses350);
  }

  private static SearchableItem item(
      OrderNumber order, String skuId, int quantity, String displayName) {
    return new SearchableItem(
        order.value() + "-" + skuId, skuId, displayName, quantity, "Compra en línea", order);
  }

  private static List<SearchIndex> searchIndexes() {
    return List.of(
        SearchIndex.fromResource(
            MongoSearchProjection.ORDERS_COLLECTION, MongoSearchProjection.ORDERS_INDEX),
        SearchIndex.fromResource(
            MongoSearchProjection.ITEMS_COLLECTION, MongoSearchProjection.ITEMS_INDEX));
  }

  private List<Object> latestVersions() {
    return searchIndexes().stream().map(index -> describe(index).get("latestVersion")).toList();
  }

  private Document describe(SearchIndex index) {
    Document current =
        mongoTemplate
            .getCollection(index.collection())
            .listSearchIndexes()
            .name(index.name())
            .first();
    assertThat(current).as("el índice %s existe", index.name()).isNotNull();
    return current;
  }
}
