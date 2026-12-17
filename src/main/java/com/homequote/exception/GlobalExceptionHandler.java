package com.homequote.exception;

import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns exceptions thrown while handling a request into RFC 9457 problem detail responses.
 *
 * <ul>
 *   <li>{@link QuoteNotFoundException}: 404 Not Found.
 *   <li>{@link IllegalArgumentException}, raised when domain validation fails: 400 Bad Request.
 *   <li>{@link IllegalStateException}, raised by a disallowed lifecycle change such as accepting an
 *       expired quote: 409 Conflict.
 *   <li>Failed {@code @Valid} checks: 400 Bad Request, with an {@code errors} map of field names to
 *       messages.
 *   <li>Unreadable JSON, malformed IDs and other Spring MVC errors: handled by {@link
 *       ResponseEntityExceptionHandler}.
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
  /**
   * Responds with 404 Not Found.
   *
   * @param exception the exception naming the missing quote
   * @return the problem detail
   */
  @ExceptionHandler(QuoteNotFoundException.class)
  public ProblemDetail handleQuoteNotFound(QuoteNotFoundException exception) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
  }

  /**
   * Responds with 400 Bad Request.
   *
   * @param exception the exception describing the invalid value
   * @return the problem detail
   */
  @ExceptionHandler(IllegalArgumentException.class)
  public ProblemDetail handleIllegalArgument(IllegalArgumentException exception) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
  }

  /**
   * Responds with 409 Conflict.
   *
   * @param exception the exception describing the disallowed change
   * @return the problem detail
   */
  @ExceptionHandler(IllegalStateException.class)
  public ProblemDetail handleIllegalState(IllegalStateException exception) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
  }

  /** Adds each invalid field and its message to the standard 400 Bad Request response. */
  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    Map<String, String> errors =
        exception.getBindingResult().getFieldErrors().stream()
            .collect(
                Collectors.toMap(
                    FieldError::getField,
                    error -> Objects.requireNonNullElse(error.getDefaultMessage(), "is invalid"),
                    (first, second) -> first,
                    TreeMap::new));
    ProblemDetail problem = exception.getBody();
    problem.setProperty("errors", errors);

    return handleExceptionInternal(exception, problem, headers, status, request);
  }
}
