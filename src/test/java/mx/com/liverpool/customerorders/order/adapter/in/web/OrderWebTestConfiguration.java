package mx.com.liverpool.customerorders.order.adapter.in.web;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import mx.com.liverpool.customerorders.order.application.FakeOrderSystem;
import mx.com.liverpool.customerorders.order.application.FakeSyncLock;
import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import mx.com.liverpool.customerorders.order.application.InMemorySyncRunRepository;
import mx.com.liverpool.customerorders.order.application.OrderQueryService;
import mx.com.liverpool.customerorders.order.application.OrderSynchronizationService;
import mx.com.liverpool.customerorders.order.application.RecordingOrderEvents;
import mx.com.liverpool.customerorders.order.application.RecordingSyncMonitor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Los casos de uso reales de Pedidos sobre fakes en memoria, sin MongoDB ni red: la copia local,
 * el sistema de pedidos y el candado de la sincronización.
 */
@TestConfiguration(proxyBeanMethods = false)
class OrderWebTestConfiguration {

  /** API key con la que arranca el contexto de las pruebas web. */
  static final String API_KEY = "clave-de-prueba-123456";

  /** Instante en el que empiezan y terminan las sincronizaciones de estas pruebas. */
  static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");

  @Bean
  InMemoryOrderRepository orderRepository() {
    return new InMemoryOrderRepository();
  }

  @Bean
  FakeOrderSystem orderSystem() {
    return new FakeOrderSystem();
  }

  @Bean
  FakeSyncLock syncLock() {
    return new FakeSyncLock();
  }

  @Bean
  OrderQueryService orderQueryService(InMemoryOrderRepository orderRepository) {
    return new OrderQueryService(orderRepository);
  }

  @Bean
  OrderSynchronizationService orderSynchronizationService(
      FakeOrderSystem orderSystem,
      InMemoryOrderRepository orderRepository,
      FakeSyncLock syncLock) {
    return new OrderSynchronizationService(
        orderSystem,
        orderRepository,
        new InMemorySyncRunRepository(),
        syncLock,
        new RecordingOrderEvents(),
        new RecordingSyncMonitor(),
        Clock.fixed(NOW, ZoneOffset.UTC));
  }
}
