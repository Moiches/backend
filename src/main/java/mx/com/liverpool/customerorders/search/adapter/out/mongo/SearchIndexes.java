package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import com.mongodb.client.MongoCollection;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Crea y actualiza los índices de MongoDB Search, y espera a que se puedan consultar.
 *
 * <p>MongoDB devuelve la definición de un índice con las opciones por omisión ya agregadas, así
 * que un índice se actualiza solo si alguna opción de su JSON no está en la definición vigente o
 * tiene otro valor. Quitar una opción del JSON no lo actualiza: para volver a un valor por
 * omisión, hay que escribirlo.
 */
final class SearchIndexes {

  private static final Logger logger = LoggerFactory.getLogger(SearchIndexes.class);
  private static final Duration POLL_INTERVAL = Duration.ofMillis(500);
  private static final String FAILED = "FAILED";

  private final MongoTemplate mongoTemplate;

  SearchIndexes(MongoTemplate mongoTemplate) {
    this.mongoTemplate = Objects.requireNonNull(mongoTemplate, "mongoTemplate");
  }

  /**
   * Crea el índice si no existe, o lo actualiza si su definición cambió. MongoDB lo construye en
   * segundo plano; mientras se reconstruye, sigue respondiendo con la versión anterior.
   *
   * @param index el índice
   */
  void ensure(SearchIndex index) {
    MongoCollection<Document> collection = existingCollection(index.collection());
    Optional<Document> current = describe(collection, index.name());
    if (current.isEmpty()) {
      collection.createSearchIndex(index.name(), index.definition());
      logger
          .atInfo()
          .addKeyValue("searchIndex", index.name())
          .log("Índice de búsqueda {} creado.", index.name());
    } else if (!contains(index.definition(), current.get().get("latestDefinition"))) {
      collection.updateSearchIndex(index.name(), index.definition());
      logger
          .atInfo()
          .addKeyValue("searchIndex", index.name())
          .log("Índice de búsqueda {} actualizado; se reconstruye.", index.name());
    }
  }

  /**
   * Espera a que todos los índices se puedan consultar.
   *
   * @param indexes los índices
   * @param timeout cuánto esperar como máximo
   * @return si todos quedaron consultables antes del plazo
   * @throws IllegalStateException si un índice no se pudo construir o si se interrumpe la espera
   */
  boolean awaitQueryable(List<SearchIndex> indexes, Duration timeout) {
    long deadline = System.nanoTime() + timeout.toNanos();
    List<SearchIndex> pending = new ArrayList<>(indexes);
    while (true) {
      pending.removeIf(this::isQueryable);
      if (pending.isEmpty()) {
        return true;
      }
      if (System.nanoTime() - deadline >= 0) {
        List<String> names = pending.stream().map(SearchIndex::name).toList();
        logger
            .atWarn()
            .addKeyValue("searchIndexes", names)
            .log(
                "Los índices de búsqueda {} no estuvieron listos en {}; las búsquedas no"
                    + " encontrarán nada hasta que lo estén.",
                names,
                timeout);
        return false;
      }
      pause();
    }
  }

  /**
   * Revisa si una definición contiene a otra: cada opción de {@code expected} está en
   * {@code actual} con el mismo valor. Las listas deben tener los mismos elementos, en cualquier
   * orden, y los números se comparan por su valor.
   *
   * @param expected la definición del JSON, o una parte
   * @param actual la definición vigente, o la parte correspondiente
   * @return si {@code actual} tiene todo lo de {@code expected}
   */
  static boolean contains(Object expected, Object actual) {
    if (expected instanceof Map<?, ?> expectedOptions) {
      return actual instanceof Map<?, ?> actualOptions
          && expectedOptions.entrySet().stream()
              .allMatch(
                  option ->
                      actualOptions.containsKey(option.getKey())
                          && contains(option.getValue(), actualOptions.get(option.getKey())));
    }
    if (expected instanceof List<?> expectedElements) {
      return actual instanceof List<?> actualElements
          && expectedElements.size() == actualElements.size()
          && expectedElements.stream()
              .allMatch(
                  element -> actualElements.stream().anyMatch(other -> contains(element, other)));
    }
    if (expected instanceof Number expectedNumber) {
      return actual instanceof Number actualNumber
          && decimal(expectedNumber).compareTo(decimal(actualNumber)) == 0;
    }
    return Objects.equals(expected, actual);
  }

  private static BigDecimal decimal(Number number) {
    return new BigDecimal(number.toString());
  }

  private boolean isQueryable(SearchIndex index) {
    Optional<Document> current =
        describe(mongoTemplate.getCollection(index.collection()), index.name());
    if (current.isPresent() && FAILED.equals(current.get().getString("status"))) {
      throw new IllegalStateException(
          "El índice de búsqueda " + index.name() + " no se pudo construir.");
    }
    return current.map(description -> description.getBoolean("queryable", false)).orElse(false);
  }

  private MongoCollection<Document> existingCollection(String name) {
    if (!mongoTemplate.collectionExists(name)) {
      try {
        mongoTemplate.createCollection(name);
      } catch (DataAccessException failure) {
        // Otra instancia pudo crearla al mismo tiempo; solo falla si sigue sin existir.
        if (!mongoTemplate.collectionExists(name)) {
          throw failure;
        }
      }
    }
    return mongoTemplate.getCollection(name);
  }

  private static Optional<Document> describe(MongoCollection<Document> collection, String name) {
    return Optional.ofNullable(collection.listSearchIndexes().name(name).first());
  }

  private static void pause() {
    try {
      Thread.sleep(POLL_INTERVAL);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(
          "Se interrumpió la espera de los índices de búsqueda.", interrupted);
    }
  }
}
