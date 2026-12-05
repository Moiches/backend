package mx.com.liverpool.customerorders.order.adapter.in.web;

import mx.com.liverpool.customerorders.order.application.port.in.OrderSystemUnavailableException;
import mx.com.liverpool.customerorders.order.application.port.in.SyncInProgressException;
import mx.com.liverpool.customerorders.order.domain.OrderNotFoundException;
import mx.com.liverpool.customerorders.shared.adapter.in.web.ErrorCode;
import mx.com.liverpool.customerorders.shared.adapter.in.web.ProblemDetails;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Convierte las excepciones de Pedidos en respuestas Problem Details con su código del contrato.
 *
 * <p>Va antes que el manejador general de shared, que atiende cualquier otra excepción como
 * error inesperado. La causa de una falla del sistema de pedidos no viaja en la respuesta: ya la
 * registró la sincronización en el log, en sus métricas y en su historial.
 */
@RestControllerAdvice(basePackageClasses = OrderExceptionHandler.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class OrderExceptionHandler {

  @ExceptionHandler(OrderNotFoundException.class)
  ResponseEntity<ProblemDetail> handleOrderNotFound() {
    return problem(HttpStatus.NOT_FOUND, ErrorCode.ORDER_NOT_FOUND);
  }

  @ExceptionHandler(SyncInProgressException.class)
  ResponseEntity<ProblemDetail> handleSyncInProgress() {
    return problem(HttpStatus.CONFLICT, ErrorCode.SYNC_IN_PROGRESS);
  }

  @ExceptionHandler(OrderSystemUnavailableException.class)
  ResponseEntity<ProblemDetail> handleOrderSystemUnavailable() {
    return problem(HttpStatus.BAD_GATEWAY, ErrorCode.ORDER_SYSTEM_UNAVAILABLE);
  }

  private static ResponseEntity<ProblemDetail> problem(HttpStatus status, ErrorCode code) {
    return ResponseEntity.status(status).body(ProblemDetails.of(status, code));
  }
}
