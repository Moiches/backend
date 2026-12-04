package mx.com.liverpool.customerorders.shared.adapter.in.web.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import mx.com.liverpool.customerorders.shared.adapter.in.web.ErrorCode;
import mx.com.liverpool.customerorders.shared.adapter.in.web.ProblemDetails;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Responde con Problem Details cuando la seguridad rechaza una solicitud.
 *
 * <p>Spring Security actúa antes que los controladores, así que sus rechazos no pasan por
 * {@link mx.com.liverpool.customerorders.shared.adapter.in.web.ApiExceptionHandler}. Esta clase
 * les da la misma forma: 401 si falta la API key o no es válida, y 403 si la clave no da acceso
 * al recurso.
 */
public class ProblemDetailsSecurityHandler
    implements AuthenticationEntryPoint, AccessDeniedHandler {

  private static final String CHALLENGE =
      "ApiKey header=\"" + ApiKeyAuthenticationFilter.HEADER_NAME + "\"";

  private final ObjectMapper objectMapper;

  /**
   * Crea el manejador.
   *
   * @param objectMapper el mapeador JSON de la aplicación, que ya sabe serializar Problem Details
   */
  public ProblemDetailsSecurityHandler(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  /**
   * Responde 401: {@code API_KEY_INVALID} si la clave no coincide y {@code API_KEY_MISSING} si
   * la solicitud no trae clave.
   *
   * @param request la solicitud rechazada
   * @param response la respuesta a escribir
   * @param authException la causa del rechazo
   * @throws IOException si no se puede escribir la respuesta
   */
  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException {
    ErrorCode code =
        authException instanceof BadCredentialsException
            ? ErrorCode.API_KEY_INVALID
            : ErrorCode.API_KEY_MISSING;
    response.setHeader(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE);
    write(request, response, HttpStatus.UNAUTHORIZED, code);
  }

  /**
   * Responde 403 con {@code ACCESS_DENIED}.
   *
   * @param request la solicitud rechazada
   * @param response la respuesta a escribir
   * @param accessDeniedException la causa del rechazo
   * @throws IOException si no se puede escribir la respuesta
   */
  @Override
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessDeniedException accessDeniedException)
      throws IOException {
    write(request, response, HttpStatus.FORBIDDEN, ErrorCode.ACCESS_DENIED);
  }

  private void write(
      HttpServletRequest request, HttpServletResponse response, HttpStatus status, ErrorCode code)
      throws IOException {
    ProblemDetail problem = ProblemDetails.of(status, code);
    problem.setInstance(URI.create(request.getRequestURI()));
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    objectMapper.writeValue(response.getOutputStream(), problem);
  }
}
