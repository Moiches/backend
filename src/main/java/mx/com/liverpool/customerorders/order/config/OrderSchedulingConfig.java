package mx.com.liverpool.customerorders.order.config;

import mx.com.liverpool.customerorders.order.adapter.in.scheduling.ScheduledOrderSync;
import mx.com.liverpool.customerorders.order.application.port.in.SynchronizeOrders;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Programa la sincronización de pedidos: al arrancar, tras {@code app.order-sync.initial-delay},
 * y cada {@code app.order-sync.interval}.
 *
 * <p>Se apaga con {@code app.order-sync.scheduled=false}, como en las pruebas de integración, que
 * sincronizan solo cuando lo piden.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(
    prefix = "app.order-sync",
    name = "scheduled",
    havingValue = "true",
    matchIfMissing = true)
public class OrderSchedulingConfig {

  /**
   * Crea el disparador programado.
   *
   * @param synchronizeOrders el caso de uso que sincroniza
   * @return el disparador
   */
  @Bean
  public ScheduledOrderSync scheduledOrderSync(SynchronizeOrders synchronizeOrders) {
    return new ScheduledOrderSync(synchronizeOrders);
  }
}
