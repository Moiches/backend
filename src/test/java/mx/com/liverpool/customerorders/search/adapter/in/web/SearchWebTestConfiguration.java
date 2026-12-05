package mx.com.liverpool.customerorders.search.adapter.in.web;

import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import mx.com.liverpool.customerorders.order.application.OrderQueryService;
import mx.com.liverpool.customerorders.search.application.InMemorySearchProjection;
import mx.com.liverpool.customerorders.search.application.RecordingSearchMonitor;
import mx.com.liverpool.customerorders.search.application.SearchService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Los casos de uso reales de Búsqueda sobre fakes en memoria, sin MongoDB: la proyección devuelve
 * lo que cada prueba le prepara.
 */
@TestConfiguration(proxyBeanMethods = false)
class SearchWebTestConfiguration {

  /** API key con la que arranca el contexto de las pruebas web. */
  static final String API_KEY = "clave-de-prueba-123456";

  @Bean
  InMemorySearchProjection searchProjection() {
    return new InMemorySearchProjection();
  }

  @Bean
  SearchService searchService(InMemorySearchProjection searchProjection) {
    return new SearchService(
        new OrderQueryService(new InMemoryOrderRepository()),
        searchProjection,
        new RecordingSearchMonitor());
  }
}
