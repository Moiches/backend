package mx.com.liverpool.customerorders;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

/**
 * Arranca la aplicación completa en un puerto libre, contra MongoDB Atlas Local en Docker.
 *
 * <p>Todas las pruebas de integración la usan, así que comparten un solo contexto de Spring y un
 * solo contenedor. Spring Boot apaga las métricas y las trazas en las pruebas;
 * {@link AutoConfigureObservability} las vuelve a encender para que la aplicación arranque con la
 * misma configuración que en producción.
 *
 * <p>Los pedidos salen de la copia JSON del repositorio, sin red, y nada sincroniza solo: cada
 * prueba sincroniza cuando lo necesita.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
    webEnvironment = WebEnvironment.RANDOM_PORT,
    properties = {
      "app.security.api-key=" + RunningApplication.API_KEY,
      "app.order-system.source=json-copy",
      "app.order-sync.scheduled=false"
    })
@AutoConfigureObservability
@Import(TestcontainersConfiguration.class)
public @interface RunningApplication {

  /** API key con la que arranca la aplicación. */
  String API_KEY = "clave-de-integracion-123456";
}
