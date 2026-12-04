package mx.com.liverpool.customerorders.shared.adapter.in.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import mx.com.liverpool.customerorders.shared.domain.InvalidValueException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Convierte los errores de la capa web en respuestas Problem Details (RFC 9457).
 *
 * <p>Cada respuesta lleva un {@link ErrorCode} en la propiedad {@code code} y, si el problema
 * está en los datos de entrada, la lista {@code invalidFields}. Un error inesperado responde
 * 500 con un mensaje genérico: su causa se registra en el log y nunca viaja en la respuesta.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  private static final String DEFAULT_PARAMETER_NAME = "parametro";
  private static final String DEFAULT_FIELD_MESSAGE = "No es válido.";

  /**
   * Responde 500 a cualquier error que ningún otro manejador atendió.
   *
   * @param ex el error
   * @param request la solicitud en curso
   * @return la respuesta Problem Details, sin datos del error
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
    logger.error("Error inesperado al atender " + request.getDescription(false), ex);
    HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
    ProblemDetail problem = ProblemDetails.of(status, ErrorCode.INTERNAL_ERROR);
    return handleExceptionInternal(ex, problem, new HttpHeaders(), status, request);
  }

  /**
   * Responde 400 cuando un dato no cumple una regla del dominio.
   *
   * @param ex el error, con el dato y la regla
   * @param request la solicitud en curso
   * @return la respuesta Problem Details con el dato en {@code invalidFields}
   */
  @ExceptionHandler(InvalidValueException.class)
  public ResponseEntity<Object> handleInvalidValue(InvalidValueException ex, WebRequest request) {
    HttpStatus status = HttpStatus.BAD_REQUEST;
    InvalidField field = new InvalidField(ex.field(), ex.getMessage());
    ProblemDetail problem = validationProblem(status, List.of(field));
    return handleExceptionInternal(ex, problem, new HttpHeaders(), status, request);
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    ProblemDetail problem = validationProblem(status, toInvalidFields(ex.getBindingResult()));
    return handleExceptionInternal(ex, problem, headers, status, request);
  }

  @Override
  protected ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<InvalidField> invalidFields = new ArrayList<>();
    for (ParameterValidationResult result : ex.getParameterValidationResults()) {
      // Un cuerpo con @Valid llega como ParameterErrors: se reporta cada campo por su nombre,
      // no el nombre del parámetro que recibe el cuerpo.
      if (result instanceof ParameterErrors errors) {
        invalidFields.addAll(toInvalidFields(errors));
        continue;
      }
      String name =
          Objects.requireNonNullElse(
              result.getMethodParameter().getParameterName(), DEFAULT_PARAMETER_NAME);
      for (MessageSourceResolvable error : result.getResolvableErrors()) {
        invalidFields.add(new InvalidField(name, message(error)));
      }
    }
    ProblemDetail problem = validationProblem(status, invalidFields);
    return handleExceptionInternal(ex, problem, headers, status, request);
  }

  @Override
  protected ResponseEntity<Object> handleMissingServletRequestParameter(
      MissingServletRequestParameterException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    InvalidField field = new InvalidField(ex.getParameterName(), "Es obligatorio.");
    ProblemDetail problem = validationProblem(status, List.of(field));
    return handleExceptionInternal(ex, problem, headers, status, request);
  }

  @Override
  protected ResponseEntity<Object> handleTypeMismatch(
      TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    String name = Objects.requireNonNullElse(ex.getPropertyName(), DEFAULT_PARAMETER_NAME);
    InvalidField field = new InvalidField(name, "No tiene un formato válido.");
    ProblemDetail problem = validationProblem(status, List.of(field));
    return handleExceptionInternal(ex, problem, headers, status, request);
  }

  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception ex,
      @Nullable Object body,
      HttpHeaders headers,
      HttpStatusCode statusCode,
      WebRequest request) {
    ResponseEntity<Object> response =
        super.handleExceptionInternal(ex, body, headers, statusCode, request);
    if (response != null
        && response.getBody() instanceof ProblemDetail problem
        && !ProblemDetails.hasCode(problem)) {
      ProblemDetails.describe(problem, ErrorCode.forStatus(statusCode));
    }
    return response;
  }

  private static List<InvalidField> toInvalidFields(Errors errors) {
    List<InvalidField> invalidFields = new ArrayList<>();
    for (FieldError error : errors.getFieldErrors()) {
      invalidFields.add(new InvalidField(error.getField(), message(error)));
    }
    for (ObjectError error : errors.getGlobalErrors()) {
      invalidFields.add(new InvalidField(error.getObjectName(), message(error)));
    }
    return invalidFields;
  }

  private static ProblemDetail validationProblem(
      HttpStatusCode status, List<InvalidField> invalidFields) {
    ProblemDetail problem = ProblemDetails.of(status, ErrorCode.VALIDATION_FAILED);
    problem.setProperty(ProblemDetails.INVALID_FIELDS, List.copyOf(invalidFields));
    return problem;
  }

  private static String message(MessageSourceResolvable error) {
    return Objects.requireNonNullElse(error.getDefaultMessage(), DEFAULT_FIELD_MESSAGE);
  }
}
