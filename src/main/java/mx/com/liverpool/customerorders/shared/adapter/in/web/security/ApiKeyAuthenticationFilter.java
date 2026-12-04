package mx.com.liverpool.customerorders.shared.adapter.in.web.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentica las solicitudes que traen la API key en el encabezado {@code X-API-Key}.
 *
 * <p>Si el encabezado falta, la solicitud sigue como anónima y las reglas de autorización
 * deciden si pasa. Si trae una clave distinta de la esperada, se rechaza en el acto. Las claves
 * se comparan por su resumen SHA-256 y en tiempo constante, para no dar pistas a quien intente
 * adivinarlas.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

  /** Encabezado que lleva la API key. */
  public static final String HEADER_NAME = "X-API-Key";

  /** Rol que recibe quien presenta una API key válida. */
  public static final String ROLE = "API_CLIENT";

  private static final String PRINCIPAL = "api-client";

  private final byte[] expectedKeyDigest;
  private final AuthenticationEntryPoint entryPoint;
  private final SecurityContextHolderStrategy contextHolder =
      SecurityContextHolder.getContextHolderStrategy();

  /**
   * Crea el filtro.
   *
   * @param expectedKey la API key válida
   * @param entryPoint quien responde cuando la clave no coincide
   */
  public ApiKeyAuthenticationFilter(String expectedKey, AuthenticationEntryPoint entryPoint) {
    this.expectedKeyDigest = digest(expectedKey);
    this.entryPoint = entryPoint;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String providedKey = request.getHeader(HEADER_NAME);
    if (providedKey == null || providedKey.isBlank()) {
      chain.doFilter(request, response);
      return;
    }
    if (!MessageDigest.isEqual(expectedKeyDigest, digest(providedKey))) {
      contextHolder.clearContext();
      entryPoint.commence(request, response, new BadCredentialsException("API key inválida"));
      return;
    }
    SecurityContext context = contextHolder.createEmptyContext();
    context.setAuthentication(
        new PreAuthenticatedAuthenticationToken(
            PRINCIPAL, null, List.of(new SimpleGrantedAuthority("ROLE_" + ROLE))));
    contextHolder.setContext(context);
    chain.doFilter(request, response);
  }

  private static byte[] digest(String key) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("La JVM no ofrece SHA-256", ex);
    }
  }
}
