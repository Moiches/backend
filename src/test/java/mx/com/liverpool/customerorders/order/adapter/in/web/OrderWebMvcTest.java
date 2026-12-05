package mx.com.liverpool.customerorders.order.adapter.in.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import mx.com.liverpool.customerorders.shared.config.SecurityConfig;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * Prueba la capa web de Pedidos con la cadena de seguridad real y los casos de uso sobre fakes en
 * memoria.
 *
 * <p>Las clases que la usan comparten un solo contexto de Spring; cada prueba deja la copia
 * local, el sistema de pedidos y el candado como los necesita antes de empezar.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@WebMvcTest(controllers = {OrderController.class, SyncController.class})
@Import({SecurityConfig.class, OrderWebTestConfiguration.class})
@TestPropertySource(properties = "app.security.api-key=" + OrderWebTestConfiguration.API_KEY)
@interface OrderWebMvcTest {}
