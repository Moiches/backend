package mx.com.liverpool.customerorders.search.adapter.out.mongo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.bson.Document;
import org.springframework.core.io.ClassPathResource;

/**
 * Un índice de MongoDB Search: su colección, su nombre y su definición.
 *
 * <p>La definición vive en {@code src/main/resources/search/<nombre>.json}, versionada con el
 * código que la consulta.
 *
 * @param collection colección indexada
 * @param name nombre del índice
 * @param definition definición del índice, con sus {@code mappings}
 */
record SearchIndex(String collection, String name, Document definition) {

  /**
   * Lee la definición de un índice de los recursos de la aplicación.
   *
   * @param collection colección indexada
   * @param name nombre del índice, que es también el del archivo JSON
   * @return el índice
   * @throws UncheckedIOException si no se puede leer la definición
   */
  static SearchIndex fromResource(String collection, String name) {
    String resource = "search/" + name + ".json";
    try {
      String json = new ClassPathResource(resource).getContentAsString(StandardCharsets.UTF_8);
      return new SearchIndex(collection, name, Document.parse(json));
    } catch (IOException failure) {
      throw new UncheckedIOException(
          "No se pudo leer la definición del índice de búsqueda " + resource, failure);
    }
  }
}
