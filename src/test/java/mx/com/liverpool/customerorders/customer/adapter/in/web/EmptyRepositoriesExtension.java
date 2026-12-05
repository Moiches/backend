package mx.com.liverpool.customerorders.customer.adapter.in.web;

import mx.com.liverpool.customerorders.customer.application.InMemoryCustomerRepository;
import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * Vacía los repositorios en memoria antes de cada prueba web de Clientes. Las clases comparten
 * el contexto de Spring, y sin esto una prueba vería los clientes o los pedidos que dejó otra
 * clase, según el orden en que corran.
 */
class EmptyRepositoriesExtension implements BeforeEachCallback {

  @Override
  public void beforeEach(ExtensionContext context) {
    ApplicationContext spring = SpringExtension.getApplicationContext(context);
    spring.getBean(InMemoryCustomerRepository.class).clear();
    spring.getBean(InMemoryOrderRepository.class).clear();
  }
}
