package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import org.bson.Document;
import org.junit.jupiter.api.Test;

/**
 * La forma de las etapas {@code $search}: qué estrategias usa cada parámetro (ADR-0011), cómo se
 * ordenan los resultados y que el texto escrito solo aparece como valor.
 */
class SearchQueriesTest {

  @Test
  void searchesOrdersInTheirIndexSortedByScoreAndOrderNumber() {
    Document search = stage(SearchQueries.orders(OrderSearch.of("3010091676", null, null, null)));

    assertThat(search.getString("index")).isEqualTo("orders_search");
    assertThat(search.get("sort", Document.class).keySet()).containsExactly("score", "orderRef");
  }

  @Test
  void searchesItemsInTheirIndexSortedByScoreOrderNumberAndItemCode() {
    Document search = stage(SearchQueries.items(ItemSearch.of("levis", null)));

    assertThat(search.getString("index")).isEqualTo("items_search");
    assertThat(search.get("sort", Document.class).keySet())
        .containsExactly("score", "orderRef", "itemId");
  }

  @Test
  void theOrderNumberIsComparedWithoutSpacesNorHyphensAndWithoutTypos() {
    Document search = SearchQueries.orders(OrderSearch.of("3010-0916 76", null, null, null));

    assertThat(operators(search, "text")).containsOnly(Map.entry("keys.orderRef", "3010091676"));
    assertThat(operators(search, "wildcard"))
        .containsOnly(Map.entry("keys.orderRef", "3010091676*"));
    assertThat(search.toJson()).doesNotContain("fuzzy").doesNotContain("autocomplete");
  }

  @Test
  void theDateIsComparedNormalizedAndWithoutTypos() {
    Document search = SearchQueries.orders(OrderSearch.of(null, "06/12", null, null));

    assertThat(operators(search, "wildcard"))
        .containsOnly(Map.entry("keys.orderStatus", "06 12*"));
    assertThat(search.toJson()).doesNotContain("fuzzy");
  }

  @Test
  void theStoreToleratesOneTypoWithTheFirstLetterFixed() {
    Document search = SearchQueries.orders(OrderSearch.of(null, null, "Santa Fé", null));

    assertThat(operators(search, "autocomplete"))
        .containsOnly(Map.entry("keys.storeName", "santa"), Map.entry("keys.storeName", "fe"));
    assertThat(operators(search, "wildcard"))
        .containsOnly(Map.entry("keys.storeNameCompact", "santafe*"));
    List<Document> fuzzy = find(search, "fuzzy");
    assertThat(fuzzy)
        .hasSize(2)
        .allSatisfy(
            options -> {
              assertThat(options.getInteger("maxEdits")).isEqualTo(1);
              assertThat(options.getInteger("prefixLength")).isEqualTo(1);
            });
  }

  @Test
  void everyParameterMustMatch() {
    Document search =
        stage(SearchQueries.orders(OrderSearch.of("3010091676", "2025-12", "santa fe", null)));

    assertThat(search.get("compound", Document.class).getList("must", Document.class)).hasSize(3);
  }

  @Test
  void eachLevelHasItsOwnFixedScore() {
    Document search = SearchQueries.items(ItemSearch.of("levis", null));

    assertThat(find(search, "constant"))
        .extracting(constant -> constant.getInteger("value"))
        .containsExactly(
            SearchQueries.EXACT_SCORE, SearchQueries.PREFIX_SCORE, SearchQueries.FUZZY_SCORE);
  }

  @Test
  void whatIsWrittenOnlyAppearsAsValues() {
    Document search =
        SearchQueries.items(ItemSearch.of("{\"$where\": \"sleep(1000)\"} *?\\", null));

    assertThat(search.toJson()).doesNotContain("$where").doesNotContain("\\\\");
    assertThat(operators(search, "wildcard"))
        .containsOnly(Map.entry("keys.displayNameCompact", "wheresleep1000*"));
  }

  private static Document stage(Document search) {
    return search.get("$search", Document.class);
  }

  /** Los pares ruta y consulta de cada operador con ese nombre, en todo el árbol. */
  private static List<Map.Entry<String, String>> operators(Document search, String name) {
    return find(search, name).stream()
        .map(operator -> Map.entry(operator.getString("path"), operator.getString("query")))
        .toList();
  }

  /** Los documentos guardados bajo esa llave, en todo el árbol y en orden. */
  private static List<Document> find(Object node, String key) {
    List<Document> found = new ArrayList<>();
    if (node instanceof Document document) {
      document.forEach(
          (name, value) -> {
            if (name.equals(key) && value instanceof Document match) {
              found.add(match);
            }
            found.addAll(find(value, key));
          });
    } else if (node instanceof List<?> list) {
      list.forEach(element -> found.addAll(find(element, key)));
    }
    return found;
  }
}
