package mx.com.liverpool.customerorders.customer.config;

import java.util.UUID;
import mx.com.liverpool.customerorders.customer.adapter.out.mongo.MongoCustomerRepository;
import mx.com.liverpool.customerorders.customer.application.CustomerService;
import mx.com.liverpool.customerorders.customer.application.port.out.CustomerRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Arma el módulo de Clientes: el repositorio de MongoDB y el servicio con sus casos de uso.
 *
 * <p>El servicio implementa los dos puertos de entrada del módulo, así que los controladores
 * reciben el mismo bean por cualquiera de ellos.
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
   * Crea el servicio de clientes y de direcciones de envío.
   *
   * @param customerRepository dónde se guardan los clientes
   * @return el servicio
   */
  @Bean
  public CustomerService customerService(CustomerRepository customerRepository) {
    return new CustomerService(customerRepository, UUID::randomUUID);
  }
}
