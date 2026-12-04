package mx.com.liverpool.customerorders.shared.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ApiKeyAuthenticationFilter;
import mx.com.liverpool.customerorders.shared.adapter.in.web.security.ProblemDetailsSecurityHandler;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

/**
 * Cadena de filtros de seguridad del servicio (ADR-0012).
 *
 * <p>Todo {@code /api/**} y los endpoints de Actuator, salvo {@code health}, exigen la API key.
 * Lo demás queda abierto, como Swagger UI y el contrato. El servicio no guarda sesiones: cada
 * solicitud se autentica sola, así que la protección CSRF no aplica.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableConfigurationProperties(ApiKeyProperties.class)
public class SecurityConfig {

  /**
   * Arma la cadena de filtros con la autenticación por API key.
   *
   * @param http el constructor de la configuración de seguridad
   * @param properties las propiedades con la API key esperada
   * @param objectMapper el mapeador JSON de la aplicación, para escribir Problem Details
   * @return la cadena de filtros
   * @throws Exception si Spring Security no puede construir la cadena
   */
  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http, ApiKeyProperties properties, ObjectMapper objectMapper)
      throws Exception {
    ProblemDetailsSecurityHandler problemHandler = new ProblemDetailsSecurityHandler(objectMapper);
    ApiKeyAuthenticationFilter apiKeyFilter =
        new ApiKeyAuthenticationFilter(properties.apiKey(), problemHandler);
    return http.csrf(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .addFilterBefore(apiKeyFilter, AnonymousAuthenticationFilter.class)
        .authorizeHttpRequests(
            requests ->
                requests
                    .requestMatchers("/api/**")
                    .authenticated()
                    .requestMatchers("/actuator/health", "/actuator/health/**")
                    .permitAll()
                    .requestMatchers("/actuator/**")
                    .authenticated()
                    .anyRequest()
                    .permitAll())
        .exceptionHandling(
            handling ->
                handling
                    .authenticationEntryPoint(problemHandler)
                    .accessDeniedHandler(problemHandler))
        .build();
  }
}
