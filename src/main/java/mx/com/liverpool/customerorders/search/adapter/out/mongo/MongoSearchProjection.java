package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import mx.com.liverpool.customerorders.search.application.port.out.ProjectionChanges;
import mx.com.liverpool.customerorders.search.application.port.out.SearchProjection;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import mx.com.liverpool.customerorders.search.domain.ResultLimit;
import mx.com.liverpool.customerorders.search.domain.SearchableItem;
import mx.com.liverpool.customerorders.search.domain.SearchableOrder;
import org.bson.Document;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.BulkOperations.BulkMode;
import org.springframework.data.mongodb.core.FindAndReplaceOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/**
 * Guarda la proyección de búsqueda en {@code search_orders} y {@code search_items}, y la consulta
 * con {@code $search} de MongoDB Search (ADR-0007).
 *
 * <p>Cada reconstrucción escribe solo lo que cambió, en una escritura masiva por colección, igual
 * que la copia local de Pedidos. MongoDB Search lee esos cambios en segundo plano, así que el
 * índice queda al día unos instantes después.
 */
public class MongoSearchProjection implements SearchProjection {

  /** Colección de los pedidos buscables. */
  public static final String ORDERS_COLLECTION = SearchOrderDocument.COLLECTION;

  /** Colección de los artículos buscables. */
  public static final String ITEMS_COLLECTION = SearchItemDocument.COLLECTION;

  /** Índice de MongoDB Search de los pedidos. */
  public static final String ORDERS_INDEX = SearchQueries.ORDERS_INDEX;

  /** Índice de MongoDB Search de los artículos. */
  public static final String ITEMS_INDEX = SearchQueries.ITEMS_INDEX;

  private static final String ID = "_id";

  private final MongoTemplate mongoTemplate;
  private final Duration indexReadyTimeout;

  /**
   * Crea la proyección.
   *
   * @param mongoTemplate el acceso a MongoDB
   * @param indexReadyTimeout cuánto esperar al arrancar a que los índices se puedan consultar
   */
  public MongoSearchProjection(MongoTemplate mongoTemplate, Duration indexReadyTimeout) {
    this.mongoTemplate = Objects.requireNonNull(mongoTemplate, "mongoTemplate");
    this.indexReadyTimeout = Objects.requireNonNull(indexReadyTimeout, "indexReadyTimeout");
  }

  /**
   * Crea los índices de MongoDB Search, o los actualiza si su definición cambió, y espera a que
   * se puedan consultar. Si no lo están en el plazo, la aplicación arranca de todos modos y lo
   * deja en el log. Se puede llamar más de una vez.
   */
  public void createIndexes() {
    SearchIndexes searchIndexes = new SearchIndexes(mongoTemplate);
    List<SearchIndex> indexes =
        List.of(
            SearchIndex.fromResource(ORDERS_COLLECTION, ORDERS_INDEX),
            SearchIndex.fromResource(ITEMS_COLLECTION, ITEMS_INDEX));
    indexes.forEach(searchIndexes::ensure);
    searchIndexes.awaitQueryable(indexes, indexReadyTimeout);
  }

  @Override
  public ProjectionChanges replaceAll(List<SearchableOrder> orders, List<SearchableItem> items) {
    ProjectionChanges orderChanges =
        replace(
            SearchOrderDocument.class,
            orders.stream().map(SearchOrderDocument::from).toList(),
            SearchOrderDocument::id);
    ProjectionChanges itemChanges =
        replace(
            SearchItemDocument.class,
            items.stream().map(SearchItemDocument::from).toList(),
            SearchItemDocument::id);
    return new ProjectionChanges(
        orderChanges.written() + itemChanges.written(),
        orderChanges.deleted() + itemChanges.deleted());
  }

  @Override
  public List<SearchableOrder> findOrders(OrderSearch search) {
    return search(
            SearchQueries.orders(search),
            search.limit(),
            ORDERS_COLLECTION,
            SearchOrderDocument.class)
        .stream()
        .map(SearchOrderDocument::toSearchableOrder)
        .toList();
  }

  @Override
  public List<SearchableItem> findItems(ItemSearch search) {
    return search(
            SearchQueries.items(search), search.limit(), ITEMS_COLLECTION, SearchItemDocument.class)
        .stream()
        .map(SearchItemDocument::toSearchableItem)
        .toList();
  }

  private <T> List<T> search(
      Document searchStage, ResultLimit limit, String collection, Class<T> type) {
    AggregationOperation search = context -> searchStage;
    Aggregation aggregation = Aggregation.newAggregation(search, Aggregation.limit(limit.value()));
    return mongoTemplate.aggregate(aggregation, collection, type).getMappedResults();
  }

  private <T> ProjectionChanges replace(
      Class<T> type, List<T> documents, Function<T, String> idOf) {
    Map<String, T> saved =
        mongoTemplate.findAll(type).stream()
            .collect(Collectors.toMap(idOf, Function.identity()));
    BulkOperations bulk = mongoTemplate.bulkOps(BulkMode.UNORDERED, type);
    Set<String> received = new HashSet<>();
    int written = 0;
    for (T document : documents) {
      String id = idOf.apply(document);
      received.add(id);
      if (document.equals(saved.get(id))) {
        continue;
      }
      bulk.replaceOne(
          Query.query(Criteria.where(ID).is(id)),
          document,
          FindAndReplaceOptions.options().upsert());
      written++;
    }
    List<String> gone = saved.keySet().stream().filter(id -> !received.contains(id)).toList();
    if (!gone.isEmpty()) {
      bulk.remove(Query.query(Criteria.where(ID).in(gone)));
    }
    if (written + gone.size() > 0) {
      bulk.execute();
    }
    return new ProjectionChanges(written, gone.size());
  }
}
