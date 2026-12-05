package mx.com.liverpool.customerorders.customer.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import mx.com.liverpool.customerorders.customer.adapter.in.demo.DemoCustomerSeeder;
import mx.com.liverpool.customerorders.customer.application.CustomerService;
import mx.com.liverpool.customerorders.customer.application.InMemoryCustomerRepository;
import mx.com.liverpool.customerorders.order.application.InMemoryOrderRepository;
import mx.com.liverpool.customerorders.order.application.OrderQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** El sembrador de los clientes de la demo solo existe con el perfil {@code demo}. */
class CustomerDemoConfigTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withUserConfiguration(CustomerDemoConfig.class)
          .withBean(
              CustomerService.class,
              () ->
                  new CustomerService(
                      new InMemoryCustomerRepository(),
                      new OrderQueryService(new InMemoryOrderRepository()),
                      UUID::randomUUID));

  @Test
  void createsTheSeederWithTheDemoProfile() {
    contextRunner
        .withPropertyValues("spring.profiles.active=demo")
        .run(context -> assertThat(context).hasSingleBean(DemoCustomerSeeder.class));
  }

  @Test
  void leavesItOutWithoutTheDemoProfile() {
    contextRunner.run(context -> assertThat(context).doesNotHaveBean(DemoCustomerSeeder.class));
  }
}
