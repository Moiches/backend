package mx.com.liverpool.customerorders.shared.adapter.in.web;

import java.util.Map;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/**
 * Arma las respuestas Problem Details (RFC 9457) con la forma común del API.
 *
 * <p>Todas llevan un título en español que corresponde a su estado HTTP, el detalle de su
 * {@link ErrorCode} y la propiedad {@code code}. Las de validación agregan
 * {@code invalidFields}.
 */
public final class ProblemDetails {

  /** Propiedad con el código de error estable. */
  public static final String CODE = "code";

  /** Propiedad con la lista de campos inválidos. */
  public static final String INVALID_FIELDS = "invalidFields";

  private ProblemDetails() {}

  /**
   * Crea una respuesta para un estado HTTP y un código de error.
   *
   * @param status el estado HTTP
   * @param code el código de error
   * @return la respuesta, lista para serializar
   */
  public static ProblemDetail of(HttpStatusCode status, ErrorCode code) {
    return describe(ProblemDetail.forStatus(status), code);
  }

  /**
   * Completa una respuesta existente con el título, el detalle y el código.
   *
   * @param problem la respuesta a completar; conserva su estado y su {@code instance}
   * @param code el código de error
   * @return la misma respuesta, ya completa
   */
  public static ProblemDetail describe(ProblemDetail problem, ErrorCode code) {
    problem.setTitle(title(problem.getStatus()));
    problem.setDetail(code.detail());
    problem.setProperty(CODE, code.name());
    return problem;
  }

  /**
   * Indica si la respuesta ya trae su código de error.
   *
   * @param problem la respuesta a revisar
   * @return {@code true} si ya tiene la propiedad {@code code}
   */
  public static boolean hasCode(ProblemDetail problem) {
    Map<String, Object> properties = problem.getProperties();
    return properties != null && properties.containsKey(CODE);
  }

  private static String title(int status) {
    return switch (status) {
      case 400 -> "Solicitud inválida";
      case 401 -> "No autenticado";
      case 403 -> "Acceso prohibido";
      case 404 -> "No encontrado";
      case 405 -> "Método no permitido";
      case 406 -> "No aceptable";
      case 409 -> "Conflicto";
      case 412 -> "Precondición fallida";
      case 415 -> "Tipo de contenido no soportado";
      case 502 -> "Falla en un sistema externo";
      case 503 -> "Servicio no disponible";
      default -> status >= 500 ? "Error interno del servidor" : "Solicitud rechazada";
    };
  }
}
