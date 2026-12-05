package mx.com.liverpool.customerorders.order.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import mx.com.liverpool.customerorders.order.adapter.in.actuator.OrderSyncHealthIndicator;
import mx.com.liverpool.customerorders.order.adapter.out.events.SpringOrderEvents;
import mx.com.liverpool.customerorders.order.adapter.out.micrometer.MicrometerSyncMonitor;
import mx.com.liverpool.customerorders.order.adapter.out.mongo.MongoOrderRepository;
import mx.com.liverpool.customerorders.order.adapter.out.mongo.MongoSyncRunRepository;
import mx.com.liverpool.customerorders.order.adapter.out.ordersystem.AntiCorruptionLayer;
import mx.com.liverpool.customerorders.order.adapter.out.ordersystem.JsonCopyOrderSystem;
import mx.com.liverpool.customerorders.order.adapter.out.ordersystem.MockApiOrderSystem;
import mx.com.liverpool.customerorders.order.adapter.out.shedlock.ShedLockSyncLock;
import mx.com.liverpool.customerorders.order.application.OrderQueryService;
import mx.com.liverpool.customerorders.order.application.OrderSynchronizationService;
import mx.com.liverpool.customerorders.order.application.port.in.QuerySyncStatus;
import mx.com.liverpool.customerorders.order.application.port.out.OrderEvents;
import mx.com.liverpool.customerorders.order.application.port.out.OrderRepository;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystem;
import mx.com.liverpool.customerorders.order.application.port.out.SyncLock;
import mx.com.liverpool.customerorders.order.application.port.out.SyncMonitor;
import mx.com.liverpool.customerorders.order.application.port.out.SyncRunRepository;
import mx.com.liverpool.customerorders.order.config.OrderSystemProperties.Source;
import net.javacrumbs.shedlock.provider.mongo.MongoLockProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.web.client.RestClient;

/**
 * Arma el módulo de Pedidos: la copia local en MongoDB, el sistema de pedidos elegido en
 * {@code app.order-system.source}, el candado, los eventos, las métricas y los casos de uso.
 *
 * <p>La sincronización programada está aparte, en {@link OrderSchedulingConfig}, para poder
 * apagarla.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({OrderSystemProperties.class, OrderSyncProperties.class})
public class OrderConfig {

  /**
   * Crea el repositorio de la copia local de los pedidos y, antes de atender solicitudes, sus
   * índices.
   *
   * @param mongoTemplate el acceso a MongoDB
   * @return el repositorio
   */
  @Bean(initMethod = "createIndexes")
  public MongoOrderRepository orderRepository(MongoTemplate mongoTemplate) {
    return new MongoOrderRepository(mongoTemplate);
  }

  /**
   * Crea el historial de sincronizaciones y, antes de atender solicitudes, sus índices.
   *
   * @param mongoTemplate el acceso a MongoDB
   * @return el historial
   */
  @Bean(initMethod = "createIndexes")
  public MongoSyncRunRepository syncRunRepository(MongoTemplate mongoTemplate) {
    return new MongoSyncRunRepository(mongoTemplate);
  }

  /**
   * Crea el sistema de pedidos: mockapi, con reintentos y circuit breaker, o la copia JSON del
   * repositorio. Los dos traducen con la misma capa anticorrupción.
   *
   * @param properties de dónde y cómo se descargan los pedidos
   * @param restClientBuilder el constructor de clientes HTTP de Spring Boot
   * @param retryRegistry los reintentos configurados en {@code resilience4j.retry}
   * @param circuitBreakerRegistry los circuit breakers configurados en
   *     {@code resilience4j.circuitbreaker}
   * @param objectMapper el lector de JSON de la copia
   * @param meterRegistry dónde se cuentan los datos sucios
   * @return el sistema de pedidos
   */
  @Bean
  public OrderSystem orderSystem(
      OrderSystemProperties properties,
      RestClient.Builder restClientBuilder,
      RetryRegistry retryRegistry,
      CircuitBreakerRegistry circuitBreakerRegistry,
      ObjectMapper objectMapper,
      MeterRegistry meterRegistry) {
    AntiCorruptionLayer antiCorruptionLayer = new AntiCorruptionLayer(meterRegistry);
    if (properties.source() == Source.JSON_COPY) {
      return new JsonCopyOrderSystem(objectMapper, antiCorruptionLayer);
    }
    RestClient restClient =
        MockApiOrderSystem.restClient(
            restClientBuilder,
            properties.baseUrl().toString(),
            properties.connectTimeout(),
            properties.readTimeout());
    return new MockApiOrderSystem(
        restClient,
        retryRegistry.retry(MockApiOrderSystem.RESILIENCE_INSTANCE),
        circuitBreakerRegistry.circuitBreaker(MockApiOrderSystem.RESILIENCE_INSTANCE),
        properties.pageSize(),
        properties.maxPages(),
        antiCorruptionLayer);
  }

  /**
   * Crea el candado de la sincronización, en la colección {@code shedlock}.
   *
   * @param mongoTemplate el acceso a MongoDB
   * @param clock el reloj de la aplicación
   * @param properties cuánto dura como máximo el candado
   * @return el candado
   */
  @Bean
  public ShedLockSyncLock syncLock(
      MongoTemplate mongoTemplate, Clock clock, OrderSyncProperties properties) {
    MongoLockProvider lockProvider =
        new MongoLockProvider(mongoTemplate.getCollection(ShedLockSyncLock.COLLECTION));
    return new ShedLockSyncLock(lockProvider, clock, properties.lockAtMostFor());
  }

  /**
   * Crea el publicador de los eventos del módulo.
   *
   * @param publisher el publicador de eventos de Spring
   * @return el publicador
   */
  @Bean
  public SpringOrderEvents orderEvents(ApplicationEventPublisher publisher) {
    return new SpringOrderEvents(publisher);
  }

  /**
   * Crea el monitor que registra cada sincronización en las métricas y en el log.
   *
   * @param meterRegistry dónde se registran las métricas
   * @return el monitor
   */
  @Bean
  public MicrometerSyncMonitor syncMonitor(MeterRegistry meterRegistry) {
    return new MicrometerSyncMonitor(meterRegistry);
  }

  /**
   * Crea el servicio de consultas sobre la copia local.
   *
   * @param orderRepository dónde está la copia local
   * @return el servicio
   */
  @Bean
  public OrderQueryService orderQueryService(OrderRepository orderRepository) {
    return new OrderQueryService(orderRepository);
  }

  /**
   * Crea el servicio que sincroniza la copia local con el sistema de pedidos.
   *
   * @param orderSystem de dónde se descargan los pedidos
   * @param orderRepository dónde está la copia local
   * @param syncRunRepository dónde queda el resultado de cada sincronización
   * @param syncLock el candado que evita sincronizaciones encimadas
   * @param orderEvents dónde se publica {@code OrdersSynchronized}
   * @param syncMonitor dónde se registran las métricas
   * @param clock el reloj de la aplicación
   * @return el servicio
   */
  @Bean
  public OrderSynchronizationService orderSynchronizationService(
      OrderSystem orderSystem,
      OrderRepository orderRepository,
      SyncRunRepository syncRunRepository,
      SyncLock syncLock,
      OrderEvents orderEvents,
      SyncMonitor syncMonitor,
      Clock clock) {
    return new OrderSynchronizationService(
        orderSystem, orderRepository, syncRunRepository, syncLock, orderEvents, syncMonitor, clock);
  }

  /**
   * Crea el indicador de salud con la última sincronización exitosa.
   *
   * @param querySyncStatus la consulta de la última sincronización exitosa
   * @param clock el reloj de la aplicación
   * @return el indicador
   */
  @Bean
  public OrderSyncHealthIndicator orderSyncHealthIndicator(
      QuerySyncStatus querySyncStatus, Clock clock) {
    return new OrderSyncHealthIndicator(querySyncStatus, clock);
  }
}
