package mx.com.liverpool.customerorders.customer.adapter.in.web;

import mx.com.liverpool.customerorders.customer.application.port.in.ConcurrentUpdateException;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerChangedException;
import mx.com.liverpool.customerorders.customer.domain.AddressLimitReachedException;
import mx.com.liverpool.customerorders.customer.domain.CustomerAlreadyExistsException;
import mx.com.liverpool.customerorders.customer.domain.CustomerNotFoundException;
import mx.com.liverpool.customerorders.customer.domain.EmailAlreadyRegisteredException;
import mx.com.liverpool.customerorders.customer.domain.ShippingAddressNotFoundException;
import mx.com.liverpool.customerorders.shared.adapter.in.web.ErrorCode;
import mx.com.liverpool.customerorders.shared.adapter.in.web.ProblemDetails;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Convierte las excepciones de Clientes en respuestas Problem Details con su código del
 * contrato.
 *
 * <p>Va antes que el manejador general de shared, que atiende cualquier otra excepción como
 * error inesperado.
 */
@RestControllerAdvice(basePackageClasses = CustomerExceptionHandler.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class CustomerExceptionHandler {

  /** Segundos que conviene esperar antes de repetir un cambio que perdió contra otros. */
  private static final String RETRY_AFTER_SECONDS = "1";

  @ExceptionHandler(CustomerNotFoundException.class)
  ResponseEntity<ProblemDetail> handleCustomerNotFound() {
    return problem(HttpStatus.NOT_FOUND, ErrorCode.CUSTOMER_NOT_FOUND);
  }

  @ExceptionHandler(ShippingAddressNotFoundException.class)
  ResponseEntity<ProblemDetail> handleShippingAddressNotFound() {
    return problem(HttpStatus.NOT_FOUND, ErrorCode.ADDRESS_NOT_FOUND);
  }

  @ExceptionHandler(CustomerAlreadyExistsException.class)
  ResponseEntity<ProblemDetail> handleCustomerAlreadyExists() {
    return problem(HttpStatus.CONFLICT, ErrorCode.CUSTOMER_ALREADY_EXISTS);
  }

  @ExceptionHandler(EmailAlreadyRegisteredException.class)
  ResponseEntity<ProblemDetail> handleEmailAlreadyRegistered() {
    return problem(HttpStatus.CONFLICT, ErrorCode.EMAIL_ALREADY_REGISTERED);
  }

  @ExceptionHandler(AddressLimitReachedException.class)
  ResponseEntity<ProblemDetail> handleAddressLimitReached() {
    return problem(HttpStatus.CONFLICT, ErrorCode.ADDRESS_LIMIT_REACHED);
  }

  @ExceptionHandler(CustomerChangedException.class)
  ResponseEntity<ProblemDetail> handleCustomerChanged() {
    return problem(HttpStatus.PRECONDITION_FAILED, ErrorCode.PRECONDITION_FAILED);
  }

  @ExceptionHandler(ConcurrentUpdateException.class)
  ResponseEntity<ProblemDetail> handleConcurrentUpdate() {
    HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
    return ResponseEntity.status(status)
        .header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS)
        .body(ProblemDetails.of(status, ErrorCode.SERVICE_UNAVAILABLE));
  }

  private static ResponseEntity<ProblemDetail> problem(HttpStatus status, ErrorCode code) {
    return ResponseEntity.status(status).body(ProblemDetails.of(status, code));
  }
}
