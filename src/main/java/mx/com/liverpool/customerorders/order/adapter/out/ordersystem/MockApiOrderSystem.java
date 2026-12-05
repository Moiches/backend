package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystem;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystemException;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * El sistema de pedidos en mockapi: descarga {@code /pedidos} y {@code /items} completos, página
 * por página, y los traduce con la capa anticorrupción.
 *
 * <p>mockapi pagina con {@code page}, que empieza en 1, y {@code limit}; una página después del
 * final responde una lista vacía. La descarga de cada colección termina con la primera página
 * incompleta.
 *
 * <p>Cada página pasa por un circuit breaker y, si falla por algo pasajero (red, timeout, 5xx o
 * 429), por reintentos con espera creciente. Si una página falla del todo, falla la descarga
 * completa, y la sincronización conserva la última copia buena.
 */
public final class MockApiOrderSystem implements OrderSystem {

  /** Nombre de la instancia de reintentos y de circuit breaker en {@code application.yaml}. */
  public static final String RESILIENCE_INSTANCE = "orderSystem";

  static final String ORDERS_PATH = "/pedidos";
  static final String ITEMS_PATH = "/items";

  private static final String PAGE_QUERY = "?page={page}&limit={limit}";

  private final RestClient restClient;
  private final Retry retry;
  private final CircuitBreaker circuitBreaker;
  private final int pageSize;
  private final int maxPages;
  private final AntiCorruptionLayer antiCorruptionLayer;

  /**
   * Crea el adaptador.
   *
   * @param restClient el cliente HTTP, ya con la URL base de mockapi y sus timeouts
   * @param retry los reintentos de cada página
   * @param circuitBreaker el circuit breaker de las llamadas a mockapi
   * @param pageSize registros por página
   * @param maxPages páginas llenas que se aceptan por colección; si hay más, la descarga falla
   * @param antiCorruptionLayer la traducción de los registros
   */
  public MockApiOrderSystem(
      RestClient restClient,
      Retry retry,
      CircuitBreaker circuitBreaker,
      int pageSize,
      int maxPages,
      AntiCorruptionLayer antiCorruptionLayer) {
    if (pageSize < 1 || maxPages < 1) {
      throw new IllegalArgumentException("El tamaño y el máximo de páginas deben ser de 1 o más.");
    }
    this.restClient = Objects.requireNonNull(restClient, "restClient");
    this.retry = Objects.requireNonNull(retry, "retry");
    this.circuitBreaker = Objects.requireNonNull(circuitBreaker, "circuitBreaker");
    this.pageSize = pageSize;
    this.maxPages = maxPages;
    this.antiCorruptionLayer = Objects.requireNonNull(antiCorruptionLayer, "antiCorruptionLayer");
  }

  /**
   * Crea el cliente HTTP hacia mockapi.
   *
   * <p>Usa HTTP/1.1: unas cuantas llamadas cada 5 minutos no ganan nada con HTTP/2, y así el
   * cliente no intenta cambiar de protocolo en las conexiones sin TLS, como las de las pruebas.
   *
   * @param builder el constructor de clientes de Spring, con sus convertidores y métricas
   * @param baseUrl la URL base de mockapi, terminada en {@code /api/v1}
   * @param connectTimeout cuánto esperar a que se abra la conexión
   * @param readTimeout cuánto esperar la respuesta de cada llamada
   * @return el cliente HTTP
   */
  public static RestClient restClient(
      RestClient.Builder builder, String baseUrl, Duration connectTimeout, Duration readTimeout) {
    HttpClient httpClient =
        HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(connectTimeout)
            .build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(readTimeout);
    return builder.baseUrl(baseUrl).requestFactory(requestFactory).build();
  }

  @Override
  public DownloadedOrders download() {
    List<JsonNode> orders = downloadAll(ORDERS_PATH);
    List<JsonNode> items = downloadAll(ITEMS_PATH);
    return antiCorruptionLayer.translate(orders, items);
  }

  private List<JsonNode> downloadAll(String path) {
    List<JsonNode> records = new ArrayList<>();
    for (int page = 1; page <= maxPages; page++) {
      JsonNode body = page(path, page);
      body.forEach(records::add);
      if (body.size() < pageSize) {
        return records;
      }
    }
    throw new OrderSystemException(
        "mockapi devolvió más de " + maxPages + " páginas llenas de " + path + ".");
  }

  private JsonNode page(String path, int page) {
    Supplier<JsonNode> call =
        CircuitBreaker.decorateSupplier(circuitBreaker, () -> request(path, page));
    try {
      return Retry.decorateSupplier(retry, call).get();
    } catch (CallNotPermittedException open) {
      throw new OrderSystemException(
          "El circuit breaker hacia mockapi está abierto; no se llamó a " + path + ".", open);
    } catch (RestClientResponseException status) {
      throw new OrderSystemException(
          "mockapi respondió " + status.getStatusCode().value() + " en " + path + ".", status);
    } catch (ResourceAccessException noAnswer) {
      throw new OrderSystemException("mockapi no respondió en " + path + ".", noAnswer);
    } catch (RestClientException unreadable) {
      throw new OrderSystemException(
          "La respuesta de mockapi en " + path + " no se pudo leer.", unreadable);
    }
  }

  private JsonNode request(String path, int page) {
    JsonNode body =
        restClient.get().uri(path + PAGE_QUERY, page, pageSize).retrieve().body(JsonNode.class);
    if (body == null || !body.isArray()) {
      throw new OrderSystemException("mockapi respondió " + path + " sin una lista de registros.");
    }
    return body;
  }
}
