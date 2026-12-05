package mx.com.liverpool.customerorders;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

/**
 * El perfil {@code cloud} incluye el perfil {@code demo}, así que la nube también siembra los
 * clientes de prueba.
 */
@SpringBootTest(classes = CloudProfileTest.NoBeans.class, webEnvironment = WebEnvironment.NONE)
@ActiveProfiles("cloud")
class CloudProfileTest {

  @Autowired private Environment environment;

  @Test
  void activatesTheDemoProfile() {
    assertThat(environment.getActiveProfiles()).contains("cloud", "demo");
  }

  /** Sin beans: la prueba solo revisa los perfiles que salen de {@code application.yaml}. */
  @Configuration(proxyBeanMethods = false)
  static class NoBeans {}
}
