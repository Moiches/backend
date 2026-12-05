package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mongodb.MongoCommandException;
import com.mongodb.ServerAddress;
import com.mongodb.client.ListSearchIndexesIterable;
import com.mongodb.client.MongoCollection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.bson.BsonDocument;
import org.bson.BsonDouble;
import org.bson.BsonInt32;
import org.bson.BsonString;
import org.bson.Document;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Cuándo una definición de índice ya está en la vigente, que MongoDB devuelve con las opciones por
 * omisión agregadas y con otro orden en las listas, y cómo se espera a que se pueda consultar.
 */
class SearchIndexesTest {

  private static final String DEFINITION =
      """
      {"mappings": {"dynamic": false, "fields": {
        "orderRef": {"type": "token"},
        "storeName": [
          {"type": "string", "analyzer": "lucene.whitespace"},
          {"type": "autocomplete", "minGrams": 1, "maxGrams": 15}
        ]
      }}}
      """;

  private final Document definition = Document.parse(DEFINITION);
  private final Document current = Document.parse(DEFINITION);

  @Test
  void theSameDefinitionIsContained() {
    assertThat(SearchIndexes.contains(definition, current)).isTrue();
  }

  @Test
  void ignoresTheDefaultsMongoDbAddsAndTheOrderOfTheLists() {
    Document withDefaults =
        Document.parse(
            """
            {"mappings": {"dynamic": false, "fields": {
              "orderRef": {"type": "token"},
              "storeName": [
                {"type": "autocomplete", "minGrams": {"$numberLong": "1"}, "maxGrams": 15.0,
                 "foldDiacritics": true, "tokenization": "edgeGram"},
                {"type": "string", "analyzer": "lucene.whitespace", "indexOptions": "offsets",
                 "store": true, "norms": "include"}
              ]
            }}}
            """);

    assertThat(SearchIndexes.contains(definition, withDefaults)).isTrue();
  }

  @Test
  void detectsChangedOptions() {
    storeNameTypes(current).get(1).put("maxGrams", 10);

    assertThat(SearchIndexes.contains(definition, current)).isFalse();
  }

  @Test
  void detectsMissingFields() {
    current.get("mappings", Document.class).get("fields", Document.class).remove("orderRef");

    assertThat(SearchIndexes.contains(definition, current)).isFalse();
  }

  @Test
  void detectsListsWithOtherElements() {
    storeNameTypes(current).get(0).put("analyzer", "lucene.standard");

    assertThat(SearchIndexes.contains(definition, current)).isFalse();
  }

  @Test
  void nothingContainsTheDefinition() {
    assertThat(SearchIndexes.contains(definition, null)).isFalse();
  }

  private static List<Document> storeNameTypes(Document definition) {
    return definition
        .get("mappings", Document.class)
        .get("fields", Document.class)
        .getList("storeName", Document.class);
  }

  /** La espera al arrancar, contra un MongoDB simulado y sin pausas reales. */
  @Nested
  class Waiting {

    private static final SearchIndex INDEX =
        new SearchIndex("search_orders", "orders_search", new Document());
    private static final Duration TIMEOUT = Duration.ofMinutes(2);

    private final MongoTemplate mongoTemplate = mock(MongoTemplate.class);
    private final ListSearchIndexesIterable<Document> listing = listingOf(mongoTemplate);
    private final List<Duration> pauses = new ArrayList<>();
    private final SearchIndexes searchIndexes = new SearchIndexes(mongoTemplate, pauses::add);

    @Test
    void keepsWaitingWhenAtlasCannotCheckTheIndex() {
      when(listing.first()).thenThrow(atlasFailure()).thenReturn(index("READY", true));

      assertThat(searchIndexes.awaitQueryable(List.of(INDEX), TIMEOUT)).isTrue();
      assertThat(pauses).containsExactly(Duration.ofMillis(500));
    }

    @Test
    void startsAnywayWhenAtlasFailsUntilTheDeadline() {
      when(listing.first()).thenThrow(atlasFailure());

      assertThat(searchIndexes.awaitQueryable(List.of(INDEX), Duration.ZERO)).isFalse();
    }

    @Test
    void checksLessOftenTheLongerItWaits() {
      Document building = index("BUILDING", false);
      when(listing.first())
          .thenReturn(building, building, building, building, building, building)
          .thenReturn(index("READY", true));

      assertThat(searchIndexes.awaitQueryable(List.of(INDEX), TIMEOUT)).isTrue();
      assertThat(pauses)
          .containsExactly(
              Duration.ofMillis(500),
              Duration.ofSeconds(1),
              Duration.ofSeconds(2),
              Duration.ofSeconds(4),
              Duration.ofSeconds(5),
              Duration.ofSeconds(5));
    }

    @Test
    void stopsWhenTheIndexCannotBeBuilt() {
      when(listing.first()).thenReturn(index("FAILED", false));

      assertThatThrownBy(() -> searchIndexes.awaitQueryable(List.of(INDEX), TIMEOUT))
          .isInstanceOf(IllegalStateException.class)
          .hasMessage("El índice de búsqueda orders_search no se pudo construir.");
    }

    @SuppressWarnings("unchecked")
    private static ListSearchIndexesIterable<Document> listingOf(MongoTemplate mongoTemplate) {
      MongoCollection<Document> collection = mock(MongoCollection.class);
      ListSearchIndexesIterable<Document> listing = mock(ListSearchIndexesIterable.class);
      when(mongoTemplate.getCollection(INDEX.collection())).thenReturn(collection);
      when(collection.listSearchIndexes()).thenReturn(listing);
      when(listing.name(INDEX.name())).thenReturn(listing);
      return listing;
    }

    private static Document index(String status, boolean queryable) {
      return new Document("name", INDEX.name())
          .append("status", status)
          .append("queryable", queryable);
    }

    /** El error que dio Atlas Free al revisar un índice recién creado. */
    private static MongoCommandException atlasFailure() {
      BsonDocument response =
          new BsonDocument("ok", new BsonDouble(0))
              .append(
                  "errmsg",
                  new BsonString(
                      "PlanExecutor error during aggregation :: caused by :: Error connecting"
                          + " to Search Index Management service."))
              .append("code", new BsonInt32(125))
              .append("codeName", new BsonString("CommandFailed"));
      return new MongoCommandException(response, new ServerAddress());
    }
  }
}
