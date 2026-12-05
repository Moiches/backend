package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import com.mongodb.MongoCommandException;
import com.mongodb.MongoException;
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
  // La primera pausa es corta porque en local los índices tardan un par de segundos; las
  // siguientes se duplican para no preguntarle a Atlas cada medio segundo mientras los construye.
  private static final Duration FIRST_PAUSE = Duration.ofMillis(500);
  private static final Duration LONGEST_PAUSE = Duration.ofSeconds(5);
  private static final String FAILED = "FAILED";

  private final MongoTemplate mongoTemplate;
  private final Pause pause;

  SearchIndexes(MongoTemplate mongoTemplate) {
    this(mongoTemplate, Thread::sleep);
  }

  SearchIndexes(MongoTemplate mongoTemplate, Pause pause) {
    this.mongoTemplate = Objects.requireNonNull(mongoTemplate, "mongoTemplate");
    this.pause = Objects.requireNonNull(pause, "pause");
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
   * Espera a que todos los índices se puedan consultar. Entre una revisión y la siguiente pasa
   * medio segundo, y cada pausa dura el doble que la anterior, hasta 5 segundos. Si MongoDB no
   * puede decir cómo va un índice, como le pasa a veces a Atlas, lo revisa en la vuelta siguiente.
   *
   * @param indexes los índices
   * @param timeout cuánto esperar como máximo
   * @return si todos quedaron consultables antes del plazo
   * @throws IllegalStateException si un índice no se pudo construir o si se interrumpe la espera
   */
  boolean awaitQueryable(List<SearchIndex> indexes, Duration timeout) {
    long deadline = System.nanoTime() + timeout.toNanos();
    List<SearchIndex> pending = new ArrayList<>(indexes);
    Duration nextPause = FIRST_PAUSE;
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
      pause(nextPause);
      Duration doubled = nextPause.multipliedBy(2);
      nextPause = doubled.compareTo(LONGEST_PAUSE) < 0 ? doubled : LONGEST_PAUSE;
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
    Optional<Document> current;
    try {
      current = describe(mongoTemplate.getCollection(index.collection()), index.name());
    } catch (MongoException failure) {
      // Atlas Free a veces no alcanza el servicio que administra los índices de búsqueda.
      logger
          .atWarn()
          .addKeyValue("searchIndex", index.name())
          .log(
              "No se pudo revisar el índice de búsqueda {}; se revisa de nuevo: {}",
              index.name(),
              reason(failure));
      return false;
    }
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

  /** El mensaje del servidor, sin la respuesta completa que el driver agrega al de la excepción. */
  private static String reason(MongoException failure) {
    return failure instanceof MongoCommandException command
        ? command.getErrorMessage()
        : failure.getMessage();
  }

  private void pause(Duration duration) {
    try {
      pause.sleep(duration);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(
          "Se interrumpió la espera de los índices de búsqueda.", interrupted);
    }
  }

  /** La pausa entre dos revisiones de los índices; las pruebas la cambian para no esperar. */
  @FunctionalInterface
  interface Pause {

    /**
     * Espera sin hacer nada.
     *
     * @param duration cuánto esperar
     * @throws InterruptedException si se interrumpe la espera
     */
    void sleep(Duration duration) throws InterruptedException;
  }
}
