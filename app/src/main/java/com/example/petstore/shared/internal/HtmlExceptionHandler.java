package com.example.petstore.shared.internal;

import com.example.petstore.shared.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * The global HTML handler (design-spec §10, ADR-0015). Within this class Spring picks the most
 * specific exception type (NFR-16). It has the lowest precedence, so a module's own advice, with a
 * higher precedence, handles its exceptions (for example an empty cart) before the catch-all here.
 * A request under {@code /api/} that no REST controller handled (an unknown API path) gets the JSON
 * {@code Error}, not a page.
 */
@ControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
class HtmlExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(HtmlExceptionHandler.class);

  @ExceptionHandler({
    NotFoundException.class,
    NoResourceFoundException.class,
    NoHandlerFoundException.class
  })
  Object notFound(HttpServletRequest request) {
    if (ErrorSupport.isApi(request)) {
      return ErrorSupport.json(HttpStatus.NOT_FOUND);
    }
    return ErrorSupport.page("shared/not_found", HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  ResponseEntity<?> methodNotSupported(
      HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
    var headers = ErrorSupport.allow(e.getSupportedHttpMethods());
    if (ErrorSupport.isApi(request)) {
      return ErrorSupport.json(HttpStatus.METHOD_NOT_ALLOWED, null, headers);
    }
    return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).headers(headers).build();
  }

  @ExceptionHandler(Exception.class)
  Object unexpected(Exception e, HttpServletRequest request) {
    HttpStatus clientError = ErrorSupport.clientError(e);
    if (clientError != null) {
      return ErrorSupport.isApi(request)
          ? ErrorSupport.json(clientError)
          : ResponseEntity.status(clientError).build();
    }
    ErrorSupport.logUnexpected(log, request, e);
    if (ErrorSupport.isApi(request)) {
      return ErrorSupport.json(HttpStatus.INTERNAL_SERVER_ERROR);
    }
    ModelAndView page = ErrorSupport.page("shared/general_error", HttpStatus.INTERNAL_SERVER_ERROR);
    return page;
  }
}
