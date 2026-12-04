package mx.com.liverpool.customerorders.customer.adapter.in.web;

import java.util.UUID;
import mx.com.liverpool.customerorders.customer.application.CustomerService;
import mx.com.liverpool.customerorders.customer.application.InMemoryCustomerRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Los casos de uso reales de Clientes sobre el repositorio en memoria, sin MongoDB. */
@TestConfiguration(proxyBeanMethods = false)
class CustomerWebTestConfiguration {

  /** API key con la que arranca el contexto de las pruebas web. */
  static final String API_KEY = "clave-de-prueba-123456";

  @Bean
  InMemoryCustomerRepository customerRepository() {
    return new InMemoryCustomerRepository();
  }

  @Bean
  CustomerService customerService(InMemoryCustomerRepository customerRepository) {
    return new CustomerService(customerRepository, UUID::randomUUID);
  }
}
