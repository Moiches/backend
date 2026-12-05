package mx.com.liverpool.customerorders.search.config;

import io.micrometer.core.instrument.MeterRegistry;
import mx.com.liverpool.customerorders.order.application.port.in.QueryOrders;
import mx.com.liverpool.customerorders.search.adapter.in.events.ProjectionRebuildListener;
import mx.com.liverpool.customerorders.search.adapter.out.micrometer.MicrometerSearchMonitor;
import mx.com.liverpool.customerorders.search.adapter.out.mongo.MongoSearchProjection;
import mx.com.liverpool.customerorders.search.application.SearchService;
import mx.com.liverpool.customerorders.search.application.port.in.RebuildSearchProjection;
import mx.com.liverpool.customerorders.search.application.port.out.SearchMonitor;
import mx.com.liverpool.customerorders.search.application.port.out.SearchProjection;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Arma el módulo de Búsqueda: la proyección en MongoDB con sus índices, las métricas, el servicio
 * con sus casos de uso y el oyente de las sincronizaciones de pedidos.
 *
 * <p>El servicio implementa todos los puertos de entrada del módulo. Depende de Pedidos solo por
 * su puerto de entrada {@link QueryOrders} y su evento {@code OrdersSynchronized} (ADR-0014).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SearchProperties.class)
public class SearchConfig {

  /**
   * Crea la proyección de búsqueda y, antes de atender solicitudes, sus índices de MongoDB Search.
   *
   * @param mongoTemplate el acceso a MongoDB
   * @param properties cuánto esperar a que los índices se puedan consultar
   * @return la proyección
   */
  @Bean(initMethod = "createIndexes")
  public MongoSearchProjection searchProjection(
      MongoTemplate mongoTemplate, SearchProperties properties) {
    return new MongoSearchProjection(mongoTemplate, properties.indexReadyTimeout());
  }

  /**
   * Crea el monitor que registra cada búsqueda en las métricas.
   *
   * @param meterRegistry dónde se registran las métricas
   * @return el monitor
   */
  @Bean
  public MicrometerSearchMonitor searchMonitor(MeterRegistry meterRegistry) {
    return new MicrometerSearchMonitor(meterRegistry);
  }

  /**
   * Crea el servicio de búsqueda.
   *
   * @param queryOrders las consultas de Pedidos
   * @param searchProjection la proyección de búsqueda
   * @param searchMonitor dónde se registran las métricas de cada búsqueda
   * @return el servicio
   */
  @Bean
  public SearchService searchService(
      QueryOrders queryOrders, SearchProjection searchProjection, SearchMonitor searchMonitor) {
    return new SearchService(queryOrders, searchProjection, searchMonitor);
  }

  /**
   * Crea el oyente que reconstruye la proyección tras cada sincronización.
   *
   * @param rebuildSearchProjection el caso de uso que reconstruye la proyección
   * @return el oyente
   */
  @Bean
  public ProjectionRebuildListener projectionRebuildListener(
      RebuildSearchProjection rebuildSearchProjection) {
    return new ProjectionRebuildListener(rebuildSearchProjection);
  }
}
