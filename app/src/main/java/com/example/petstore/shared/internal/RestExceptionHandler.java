package com.example.petstore.shared.internal;

import com.example.petstore.shared.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * The global REST handler for {@code @RestController}s (design-spec §4, §10, ADR-0015): JSON {@code
 * Error} with the correlation ID and never an exception message. Ordered just ahead of {@link
 * HtmlExceptionHandler}, so REST controllers get JSON; a module's own advice still goes first.
 */
@RestControllerAdvice(annotations = org.springframework.web.bind.annotation.RestController.class)
@Order(Ordered.LOWEST_PRECEDENCE - 10)
class RestExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(RestExceptionHandler.class);

  @ExceptionHandler({NotFoundException.class, NoResourceFoundException.class})
  ResponseEntity<ErrorBody> notFound() {
    return ErrorSupport.json(HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  ResponseEntity<ErrorBody> methodNotSupported(HttpRequestMethodNotSupportedException e) {
    return ErrorSupport.json(
        HttpStatus.METHOD_NOT_ALLOWED, null, ErrorSupport.allow(e.getSupportedHttpMethods()));
  }

  /** Bean Validation failures: {@code fields} maps each field to its message key (§4). */
  @ExceptionHandler(BindException.class)
  ResponseEntity<ErrorBody> invalid(BindException e) {
    Map<String, String> fields = new LinkedHashMap<>();
    for (FieldError error : e.getBindingResult().getFieldErrors()) {
      fields.putIfAbsent(error.getField(), messageKey(error));
    }
    return ErrorSupport.json(
        HttpStatus.BAD_REQUEST, fields, org.springframework.http.HttpHeaders.EMPTY);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<ErrorBody> unreadable() {
    return ErrorSupport.json(HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ErrorBody> unexpected(Exception e, HttpServletRequest request) {
    HttpStatus clientError = ErrorSupport.clientError(e);
    if (clientError != null) {
      return ErrorSupport.json(clientError);
    }
    ErrorSupport.logUnexpected(log, request, e);
    return ErrorSupport.json(HttpStatus.INTERNAL_SERVER_ERROR);
  }

  /**
   * The message key of a field error: the constraint's message template ({@code
   * {contact.familyName.required}} gives {@code contact.familyName.required}). Boot's validator has
   * already resolved the text from the bundle, so the template is read from the violation.
   */
  private static String messageKey(FieldError error) {
    String template =
        error.contains(ConstraintViolation.class)
            ? error.unwrap(ConstraintViolation.class).getMessageTemplate()
            : error.getDefaultMessage();
    if (template != null && template.startsWith("{") && template.endsWith("}")) {
      return template.substring(1, template.length() - 1);
    }
    return template;
  }
}
