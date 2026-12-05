package mx.com.liverpool.customerorders.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Los registros reales del sistema de pedidos, tal como los devolvió mockapi: se leen de la copia
 * JSON del repositorio, la misma que usa el origen {@code json-copy}.
 *
 * <p>Cada llamada devuelve registros nuevos, que cada prueba puede ensuciar sin afectar a otras.
 */
public final class RealOrderRecords {

  private static final String ORDERS_RESOURCE = "order-system/pedidos.json";
  private static final String ITEMS_RESOURCE = "order-system/items.json";
  private static final ObjectMapper JSON = new ObjectMapper();

  private RealOrderRecords() {}

  /**
   * Los 8 registros de {@code /pedidos}.
   *
   * @return los registros, en el orden de mockapi
   */
  public static List<JsonNode> orders() {
    return records(ORDERS_RESOURCE);
  }

  /**
   * Los 11 registros de {@code /items}.
   *
   * @return los registros, en el orden de mockapi
   */
  public static List<JsonNode> items() {
    return records(ITEMS_RESOURCE);
  }

  /**
   * El cuerpo de {@code /pedidos}, como lo devuelve mockapi.
   *
   * @return el JSON de los 8 pedidos
   */
  public static String ordersJson() {
    return text(ORDERS_RESOURCE);
  }

  /**
   * El cuerpo de {@code /items}, como lo devuelve mockapi.
   *
   * @return el JSON de los 11 detalles de artículos
   */
  public static String itemsJson() {
    return text(ITEMS_RESOURCE);
  }

  private static List<JsonNode> records(String resource) {
    try {
      List<JsonNode> records = new ArrayList<>();
      JSON.readTree(text(resource)).forEach(records::add);
      return records;
    } catch (IOException invalid) {
      throw new UncheckedIOException(invalid);
    }
  }

  private static String text(String resource) {
    try (InputStream input =
        RealOrderRecords.class.getClassLoader().getResourceAsStream(resource)) {
      if (input == null) {
        throw new IllegalStateException("No existe el recurso " + resource);
      }
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException unreadable) {
      throw new UncheckedIOException(unreadable);
    }
  }
}
