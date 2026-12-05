package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Test;

/**
 * Cuándo una definición de índice ya está en la vigente: MongoDB la devuelve con las opciones por
 * omisión agregadas y con otro orden en las listas.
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
}
