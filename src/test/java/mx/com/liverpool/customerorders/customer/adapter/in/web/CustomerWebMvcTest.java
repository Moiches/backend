package mx.com.liverpool.customerorders.customer.adapter.in.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import mx.com.liverpool.customerorders.shared.config.SecurityConfig;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * Prueba la capa web de Clientes con la cadena de seguridad real y los casos de uso sobre los
 * repositorios en memoria.
 *
 * <p>Las clases que la usan comparten un solo contexto de Spring; antes de cada prueba, {@link
 * EmptyRepositoriesExtension} vacía los repositorios.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@WebMvcTest(controllers = {CustomerController.class, ShippingAddressController.class})
@Import({SecurityConfig.class, CustomerWebTestConfiguration.class})
@TestPropertySource(properties = "app.security.api-key=" + CustomerWebTestConfiguration.API_KEY)
@ExtendWith(EmptyRepositoriesExtension.class)
@interface CustomerWebMvcTest {}
