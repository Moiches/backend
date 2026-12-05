package mx.com.liverpool.customerorders.customer.config;

import java.util.UUID;
import mx.com.liverpool.customerorders.customer.adapter.in.events.OrdersSynchronizedListener;
import mx.com.liverpool.customerorders.customer.adapter.out.mongo.MongoCustomerRepository;
import mx.com.liverpool.customerorders.customer.application.CustomerService;
import mx.com.liverpool.customerorders.customer.application.port.in.RefreshCustomerOrders;
import mx.com.liverpool.customerorders.customer.application.port.out.CustomerRepository;
import mx.com.liverpool.customerorders.order.application.port.in.QueryOrders;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Arma el módulo de Clientes: el repositorio de MongoDB, el servicio con sus casos de uso y el
 * oyente de las sincronizaciones de pedidos.
 *
 * <p>El servicio implementa todos los puertos de entrada del módulo, así que los controladores
 * y el oyente de eventos reciben el mismo bean por cualquiera de ellos. Depende de Pedidos solo
 * por su puerto de entrada {@link QueryOrders} y su evento {@code OrdersSynchronized}.
 */
@Configuration(proxyBeanMethods = false)
public class CustomerConfig {

  /**
   * Crea el repositorio de clientes y, antes de atender solicitudes, sus índices.
   *
   * @param mongoTemplate el acceso a MongoDB
   * @return el repositorio
   */
  @Bean(initMethod = "createIndexes")
  public MongoCustomerRepository customerRepository(MongoTemplate mongoTemplate) {
    return new MongoCustomerRepository(mongoTemplate);
  }

  /**
   * Crea el servicio de clientes, de sus direcciones de envío y de sus pedidos.
   *
   * @param customerRepository dónde se guardan los clientes
   * @param queryOrders las consultas de Pedidos
   * @return el servicio
   */
  @Bean
  public CustomerService customerService(
      CustomerRepository customerRepository, QueryOrders queryOrders) {
    return new CustomerService(customerRepository, queryOrders, UUID::randomUUID);
  }

  /**
   * Crea el oyente que recalcula los pedidos de los clientes tras cada sincronización.
   *
   * @param refreshCustomerOrders el caso de uso que recalcula los pedidos
   * @return el oyente
   */
  @Bean
  public OrdersSynchronizedListener ordersSynchronizedListener(
      RefreshCustomerOrders refreshCustomerOrders) {
    return new OrdersSynchronizedListener(refreshCustomerOrders);
  }
}
