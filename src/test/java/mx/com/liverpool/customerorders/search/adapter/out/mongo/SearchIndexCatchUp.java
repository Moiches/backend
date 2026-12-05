package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/**
 * Espera a que MongoDB Search alcance lo último que se escribió en la proyección de búsqueda.
 *
 * <p>MongoDB Search indexa los cambios unos instantes después de escribirlos. Para saber que ya
 * llegó a una escritura, se escribe un testigo con una marca única, se espera a que
 * {@code $search} lo encuentre y se borra: los cambios se indexan en orden, así que para entonces
 * ya está indexado todo lo anterior. El testigo borrado no vuelve a salir en las búsquedas,
 * porque {@code $search} trae cada resultado de la colección por su {@code _id}.
 */
public final class SearchIndexCatchUp {

  private static final Duration TIMEOUT = Duration.ofSeconds(30);
  private static final Duration POLL_INTERVAL = Duration.ofMillis(200);

  private SearchIndexCatchUp() {}

  /**
   * Espera a que los dos índices de búsqueda reflejen todo lo escrito hasta ahora.
   *
   * @param mongoTemplate el acceso a MongoDB
   */
  public static void awaitIndexes(MongoTemplate mongoTemplate) {
    awaitIndex(
        mongoTemplate,
        SearchOrderDocument.COLLECTION,
        SearchQueries.ORDERS_INDEX,
        SearchOrderDocument.STORE_NAME_COMPACT_KEY);
    awaitIndex(
        mongoTemplate,
        SearchItemDocument.COLLECTION,
        SearchQueries.ITEMS_INDEX,
        SearchItemDocument.DISPLAY_NAME_COMPACT_KEY);
  }

  private static void awaitIndex(
      MongoTemplate mongoTemplate, String collection, String index, String path) {
    String mark = "testigo" + UUID.randomUUID().toString().replace("-", "");
    Query witness = Query.query(Criteria.where("_id").is(mark));
    mongoTemplate.upsert(witness, new Update().set(path, mark), collection);
    try {
      await()
          .atMost(TIMEOUT)
          .pollInterval(POLL_INTERVAL)
          .ignoreExceptions()
          .until(() -> finds(mongoTemplate, collection, index, path, mark));
    } finally {
      mongoTemplate.remove(witness, collection);
    }
  }

  private static boolean finds(
      MongoTemplate mongoTemplate, String collection, String index, String path, String mark) {
    Document text = new Document("path", path).append("query", mark);
    Document search = new Document("$search", new Document("index", index).append("text", text));
    return mongoTemplate.getCollection(collection).aggregate(List.of(search)).first() != null;
  }
}
