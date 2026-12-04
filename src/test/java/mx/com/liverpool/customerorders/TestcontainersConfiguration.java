package mx.com.liverpool.customerorders;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.mongodb.MongoDBAtlasLocalContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Levanta MongoDB Atlas Local en Docker para las pruebas de integración.
 *
 * <p>La imagen queda fijada a la versión 8.0, la misma que corre en Atlas Free. Spring Boot 3.5
 * no conecta esta imagen por sí solo, así que la cadena de conexión se registra a mano.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

  static final DockerImageName ATLAS_LOCAL_IMAGE =
      DockerImageName.parse("mongodb/mongodb-atlas-local:8.0");

  static final String DATABASE = "customer_orders";

  @Bean
  MongoDBAtlasLocalContainer mongoDbAtlasLocal() {
    return new MongoDBAtlasLocalContainer(ATLAS_LOCAL_IMAGE);
  }

  @Bean
  DynamicPropertyRegistrar mongoDbProperties(MongoDBAtlasLocalContainer mongoDb) {
    return registry -> {
      registry.add("spring.data.mongodb.uri", mongoDb::getConnectionString);
      registry.add("spring.data.mongodb.database", () -> DATABASE);
    };
  }
}
