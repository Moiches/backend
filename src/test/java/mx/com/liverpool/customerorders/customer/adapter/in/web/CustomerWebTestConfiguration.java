package mx.com.liverpool.customerorders.customer.adapter.in.web;

import java.util.UUID;
import mx.com.liverpool.customerorders.customer.application.CustomerService;
import mx.com.liverpool.customerorders.customer.application.InMemoryCustomerRepository;
import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import mx.com.liverpool.customerorders.order.application.OrderQueryService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Los casos de uso reales de Clientes sobre repositorios en memoria, sin MongoDB: el de clientes y
 * la copia local de pedidos que consultan.
 */
@TestConfiguration(proxyBeanMethods = false)
class CustomerWebTestConfiguration {

  /** API key con la que arranca el contexto de las pruebas web. */
  static final String API_KEY = "clave-de-prueba-123456";

  @Bean
  InMemoryCustomerRepository customerRepository() {
    return new InMemoryCustomerRepository();
  }

  @Bean
  InMemoryOrderRepository orderRepository() {
    return new InMemoryOrderRepository();
  }

  @Bean
  CustomerService customerService(
      InMemoryCustomerRepository customerRepository, InMemoryOrderRepository orderRepository) {
    return new CustomerService(
        customerRepository, new OrderQueryService(orderRepository), UUID::randomUUID);
  }
}
