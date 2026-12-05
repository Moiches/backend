package mx.com.liverpool.customerorders.shared.adapter.in.web;

import org.springframework.http.HttpStatusCode;

/**
 * Códigos de error estables que acompañan a cada respuesta Problem Details.
 *
 * <p>Viajan en la propiedad {@code code} para que los clientes del API reaccionen a un error
 * sin interpretar textos. Cada código trae un detalle en español pensado para personas.
 */
public enum ErrorCode {

  /** La solicitud no trae el encabezado {@code X-API-Key}. */
  API_KEY_MISSING("Envía la API key en el encabezado X-API-Key."),

  /** El encabezado {@code X-API-Key} trae una clave distinta de la esperada. */
  API_KEY_INVALID("La API key del encabezado X-API-Key no es válida."),

  /** La solicitud no tiene permiso, como una escritura fuera de la API sin token CSRF. */
  ACCESS_DENIED("No tienes permiso para hacer esta solicitud."),

  /** Algún dato de entrada no cumple sus reglas; el detalle va en {@code invalidFields}. */
  VALIDATION_FAILED("Uno o más datos no son válidos; revisa invalidFields."),

  /** La solicitud no se pudo interpretar, por ejemplo por un JSON mal formado. */
  MALFORMED_REQUEST("La solicitud no se pudo interpretar; revisa su formato."),

  /** No existe un recurso en la ruta solicitada. */
  RESOURCE_NOT_FOUND("No existe el recurso solicitado."),

  /** No existe un cliente con el {@code userId} de la ruta. */
  CUSTOMER_NOT_FOUND("No existe un cliente con ese userId."),

  /** El cliente no tiene una dirección de envío con el {@code addressId} de la ruta. */
  ADDRESS_NOT_FOUND("El cliente no tiene una dirección de envío con ese addressId."),

  /** La copia local no tiene un pedido con el {@code orderRef} de la ruta. */
  ORDER_NOT_FOUND("No existe un pedido con ese número."),

  /** El recurso existe, pero no admite el método HTTP usado. */
  METHOD_NOT_ALLOWED("El recurso no admite este método HTTP."),

  /** El recurso no puede responder en ninguno de los formatos pedidos en {@code Accept}. */
  NOT_ACCEPTABLE("El recurso no puede responder en el formato pedido en Accept."),

  /** El recurso no acepta el {@code Content-Type} de la solicitud. */
  UNSUPPORTED_MEDIA_TYPE("El recurso no acepta el Content-Type de la solicitud."),

  /** Ya existe un cliente con ese {@code userId}. */
  CUSTOMER_ALREADY_EXISTS("Ya existe un cliente con ese userId."),

  /** Otro cliente ya tiene ese correo, sin distinguir mayúsculas. */
  EMAIL_ALREADY_REGISTERED("Ya hay un cliente registrado con ese correo."),

  /** El cliente ya tiene el máximo de direcciones de envío. */
  ADDRESS_LIMIT_REACHED(
      "El cliente ya tiene 10 direcciones de envío; borra una antes de agregar otra."),

  /** Otra sincronización con el sistema de pedidos tiene el candado. */
  SYNC_IN_PROGRESS("Ya hay una sincronización en curso; intenta en unos minutos."),

  /** El recurso cambió desde que se leyó: el {@code If-Match} ya no coincide. */
  PRECONDITION_FAILED(
      "El recurso cambió desde que lo consultaste; vuelve a leerlo y repite el cambio."),

  /** El servicio no pudo atender la solicitud por ahora. */
  SERVICE_UNAVAILABLE("El servicio no pudo atender la solicitud; intenta más tarde."),

  /** Cualquier otro rechazo del lado del cliente que no tiene un código propio. */
  REQUEST_REJECTED("El servicio rechazó la solicitud."),

  /** Un error inesperado del servicio; su causa queda en el log, no en la respuesta. */
  INTERNAL_ERROR("Ocurrió un error inesperado."),

  /** El sistema de pedidos no respondió; la copia local conserva la última versión buena. */
  ORDER_SYSTEM_UNAVAILABLE(
      "El sistema de pedidos no respondió; se conserva la última copia buena.");

  private final String detail;

  ErrorCode(String detail) {
    this.detail = detail;
  }

  /**
   * Devuelve el detalle en español que acompaña al código.
   *
   * @return el texto para la propiedad {@code detail}
   */
  public String detail() {
    return detail;
  }

  /**
   * Elige el código genérico para un estado HTTP que no trae un código propio.
   *
   * @param status el estado HTTP de la respuesta
   * @return el código que mejor describe ese estado
   */
  public static ErrorCode forStatus(HttpStatusCode status) {
    return switch (status.value()) {
      case 400 -> MALFORMED_REQUEST;
      case 403 -> ACCESS_DENIED;
      case 404 -> RESOURCE_NOT_FOUND;
      case 405 -> METHOD_NOT_ALLOWED;
      case 406 -> NOT_ACCEPTABLE;
      case 415 -> UNSUPPORTED_MEDIA_TYPE;
      case 503 -> SERVICE_UNAVAILABLE;
      default -> status.is4xxClientError() ? REQUEST_REJECTED : INTERNAL_ERROR;
    };
  }
}
