package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystem;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystemException;

/**
 * El sistema de pedidos leído de su copia JSON en el repositorio, en {@code order-system/}.
 *
 * <p>La copia guarda los registros que mockapi devolvía el 4 de diciembre de 2026, sin corregir,
 * y pasa por la misma capa anticorrupción. Sirve para la demo y las pruebas sin red.
 */
public final class JsonCopyOrderSystem implements OrderSystem {

  static final String ORDERS_RESOURCE = "order-system/pedidos.json";
  static final String ITEMS_RESOURCE = "order-system/items.json";

  private final ObjectMapper objectMapper;
  private final AntiCorruptionLayer antiCorruptionLayer;
  private final String ordersResource;
  private final String itemsResource;

  /**
   * Crea el adaptador.
   *
   * @param objectMapper el lector de JSON
   * @param antiCorruptionLayer la traducción de los registros
   */
  public JsonCopyOrderSystem(ObjectMapper objectMapper, AntiCorruptionLayer antiCorruptionLayer) {
    this(objectMapper, antiCorruptionLayer, ORDERS_RESOURCE, ITEMS_RESOURCE);
  }

  JsonCopyOrderSystem(
      ObjectMapper objectMapper,
      AntiCorruptionLayer antiCorruptionLayer,
      String ordersResource,
      String itemsResource) {
    this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    this.antiCorruptionLayer = Objects.requireNonNull(antiCorruptionLayer, "antiCorruptionLayer");
    this.ordersResource = Objects.requireNonNull(ordersResource, "ordersResource");
    this.itemsResource = Objects.requireNonNull(itemsResource, "itemsResource");
  }

  @Override
  public DownloadedOrders download() {
    return antiCorruptionLayer.translate(records(ordersResource), records(itemsResource));
  }

  private List<JsonNode> records(String resource) {
    try (InputStream input =
        JsonCopyOrderSystem.class.getClassLoader().getResourceAsStream(resource)) {
      if (input == null) {
        throw new OrderSystemException("No existe la copia " + resource + ".");
      }
      JsonNode records = objectMapper.readTree(input);
      if (!records.isArray()) {
        throw new OrderSystemException("La copia " + resource + " no es una lista de registros.");
      }
      List<JsonNode> list = new ArrayList<>(records.size());
      records.forEach(list::add);
      return list;
    } catch (IOException unreadable) {
      throw new OrderSystemException("No se pudo leer la copia " + resource + ".", unreadable);
    }
  }
}
