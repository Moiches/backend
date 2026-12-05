package mx.com.liverpool.customerorders.customer.config;

import mx.com.liverpool.customerorders.customer.adapter.in.demo.DemoCustomerSeeder;
import mx.com.liverpool.customerorders.customer.adapter.in.demo.DemoCustomers;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageCustomers;
import mx.com.liverpool.customerorders.customer.application.port.in.ManageShippingAddresses;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Siembra los clientes de la demo con el perfil {@code demo}.
 *
 * <p>Lo activan el Compose local y el perfil {@code cloud}, que lo incluye por el grupo de
 * perfiles de {@code application.yaml}. Las pruebas no lo activan, así que empiezan sin clientes.
 */
@Configuration(proxyBeanMethods = false)
@Profile("demo")
public class CustomerDemoConfig {

  /**
   * Crea el sembrador de los clientes de la demo.
   *
   * @param customers el caso de uso que da de alta a los clientes
   * @param shippingAddresses el caso de uso que les agrega direcciones de envío
   * @return el sembrador
   */
  @Bean
  public DemoCustomerSeeder demoCustomerSeeder(
      ManageCustomers customers, ManageShippingAddresses shippingAddresses) {
    return new DemoCustomerSeeder(customers, shippingAddresses, DemoCustomers.all());
  }
}
