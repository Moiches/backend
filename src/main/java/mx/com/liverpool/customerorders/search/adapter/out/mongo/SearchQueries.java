package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import java.util.ArrayList;
import java.util.List;
import mx.com.liverpool.customerorders.search.domain.ItemSearch;
import mx.com.liverpool.customerorders.search.domain.OrderSearch;
import mx.com.liverpool.customerorders.search.domain.SearchTerm;
import org.bson.Document;

/**
 * Arma las etapas {@code $search} de las búsquedas, como documentos BSON.
 *
 * <p>Cada parámetro tiene niveles que se excluyen entre sí, cada uno con un puntaje fijo:
 *
 * <ul>
 *   <li><b>Exacta</b> ({@value #EXACT_SCORE}): la clave completa es igual a la consulta; en el
 *       texto libre se comparan las formas compactas.
 *   <li><b>Prefijo</b> ({@value #PREFIX_SCORE}): la consulta es el inicio de la clave; en el texto
 *       libre, cada palabra es el inicio de alguna palabra, o la consulta compacta es el inicio del
 *       texto compacto.
 *   <li><b>Aproximada</b> ({@value #FUZZY_SCORE}): solo en el texto libre (ADR-0011); cada palabra
 *       es el inicio de alguna palabra o está a un error de una, con la primera letra fija.
 * </ul>
 *
 * <p>El resultado debe cumplir todos los parámetros, y su puntaje es la suma de los de cada uno.
 * Como hay a lo más tres parámetros, la suma ordena primero por cuántos coinciden exactos, luego
 * por cuántos por prefijo y al final por los aproximados. Los empates se ordenan por número de
 * pedido como texto.
 */
final class SearchQueries {

  /** Puntaje de una coincidencia exacta. */
  static final int EXACT_SCORE = 100;

  /** Puntaje de una coincidencia por prefijo. */
  static final int PREFIX_SCORE = 10;

  /** Puntaje de una coincidencia aproximada. */
  static final int FUZZY_SCORE = 1;

  /** Índice de MongoDB Search de {@code search_orders}. */
  static final String ORDERS_INDEX = "orders_search";

  /** Índice de MongoDB Search de {@code search_items}. */
  static final String ITEMS_INDEX = "items_search";

  private static final String MUST = "must";
  private static final String MUST_NOT = "mustNot";
  private static final String PATH = "path";
  private static final String QUERY = "query";
  private static final String TEXT = "text";

  private SearchQueries() {}

  /**
   * Arma la etapa {@code $search} de una búsqueda de pedidos. El número de pedido se compara en
   * su forma compacta, así que se ignoran los espacios y guiones de la consulta.
   *
   * @param search la búsqueda
   * @return la etapa
   */
  static Document orders(OrderSearch search) {
    List<Document> parameters = new ArrayList<>();
    search
        .orderRef()
        .map(term -> exactOrPrefix(SearchOrderDocument.ORDER_REF_KEY, term.compact()))
        .ifPresent(parameters::add);
    search
        .orderStatus()
        .map(term -> exactOrPrefix(SearchOrderDocument.ORDER_STATUS_KEY, term.normalized()))
        .ifPresent(parameters::add);
    search
        .storeName()
        .map(
            term ->
                freeText(
                    SearchOrderDocument.STORE_NAME_KEY,
                    SearchOrderDocument.STORE_NAME_COMPACT_KEY,
                    term))
        .ifPresent(parameters::add);
    Document sort = byScore().append(SearchOrderDocument.ORDER_REF, 1);
    return search(ORDERS_INDEX, parameters, sort);
  }

  /**
   * Arma la etapa {@code $search} de una búsqueda de artículos. Los empates de un mismo pedido se
   * ordenan por código de artículo.
   *
   * @param search la búsqueda
   * @return la etapa
   */
  static Document items(ItemSearch search) {
    Document displayName =
        freeText(
            SearchItemDocument.DISPLAY_NAME_KEY,
            SearchItemDocument.DISPLAY_NAME_COMPACT_KEY,
            search.displayName());
    Document sort =
        byScore().append(SearchItemDocument.ORDER_REF, 1).append(SearchItemDocument.ITEM_ID, 1);
    return search(ITEMS_INDEX, List.of(displayName), sort);
  }

  /** Un parámetro sin tolerancia a errores: el número de pedido o la fecha. */
  private static Document exactOrPrefix(String path, String query) {
    Document exact = text(path, query);
    Document prefix =
        compound(
            new Document(MUST, List.of(wildcard(path, query))).append(MUST_NOT, List.of(exact)));
    return compound(anyOf(scored(exact, EXACT_SCORE), scored(prefix, PREFIX_SCORE)));
  }

  /** Un parámetro de texto libre: la tienda o el nombre del artículo. */
  private static Document freeText(String wordsPath, String compactPath, SearchTerm term) {
    String compact = term.compact();
    Document exact = text(compactPath, compact);
    Document everyWordPrefix =
        compound(
            new Document(
                MUST, term.words().stream().map(word -> autocomplete(wordsPath, word)).toList()));
    Document compactPrefix = wildcard(compactPath, compact);
    Document prefix =
        compound(anyOf(everyWordPrefix, compactPrefix).append(MUST_NOT, List.of(exact)));
    List<Document> everyWordClose =
        term.words().stream()
            .map(word -> compound(anyOf(autocomplete(wordsPath, word), fuzzy(wordsPath, word))))
            .toList();
    Document fuzzy =
        compound(
            new Document(MUST, everyWordClose)
                .append(MUST_NOT, List.of(exact, everyWordPrefix, compactPrefix)));
    return compound(
        anyOf(
            scored(exact, EXACT_SCORE), scored(prefix, PREFIX_SCORE), scored(fuzzy, FUZZY_SCORE)));
  }

  private static Document search(String index, List<Document> parameters, Document sort) {
    return new Document(
        "$search",
        new Document("index", index)
            .append("compound", new Document(MUST, parameters))
            .append("sort", sort));
  }

  private static Document byScore() {
    return new Document("score", new Document("$meta", "searchScore"));
  }

  /** Le da un puntaje fijo a lo que coincide con el operador. */
  private static Document scored(Document operator, int score) {
    return compound(
        new Document(MUST, List.of(operator))
            .append("score", new Document("constant", new Document("value", score))));
  }

  /** Las cláusulas de un {@code compound} que coincide con al menos uno de los operadores. */
  private static Document anyOf(Document... operators) {
    return new Document("should", List.of(operators)).append("minimumShouldMatch", 1);
  }

  private static Document compound(Document clauses) {
    return new Document("compound", clauses);
  }

  private static Document text(String path, String query) {
    return new Document(TEXT, new Document(PATH, path).append(QUERY, query));
  }

  private static Document fuzzy(String path, String word) {
    return new Document(
        TEXT,
        new Document(PATH, path)
            .append(QUERY, word)
            .append("fuzzy", new Document("maxEdits", 1).append("prefixLength", 1)));
  }

  private static Document autocomplete(String path, String word) {
    return new Document("autocomplete", new Document(PATH, path).append(QUERY, word));
  }

  private static Document wildcard(String path, String prefix) {
    return new Document(
        "wildcard",
        new Document(PATH, path)
            .append(QUERY, escapeWildcards(prefix) + "*")
            .append("allowAnalyzedField", true));
  }

  private static String escapeWildcards(String text) {
    return text.replace("\\", "\\\\").replace("*", "\\*").replace("?", "\\?");
  }
}
