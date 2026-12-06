package com.example.petstore.shared.internal;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.servlet.ModelAndView;

/** What the HTML and REST handlers share (design-spec §10). */
final class ErrorSupport {

  private static final String API_PREFIX = "/api/";

  private ErrorSupport() {}

  static String correlationId() {
    return MDC.get(CorrelationIdFilter.MDC_KEY);
  }

  /** Whether the request is for the REST API, by path (design-spec §4, §10). */
  static boolean isApi(HttpServletRequest request) {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    return path.startsWith(API_PREFIX);
  }

  static ResponseEntity<ErrorBody> json(
      HttpStatus status, Map<String, String> fields, HttpHeaders headers) {
    return ResponseEntity.status(status)
        .headers(headers)
        .body(new ErrorBody(status.value(), status.getReasonPhrase(), correlationId(), fields));
  }

  static ResponseEntity<ErrorBody> json(HttpStatus status) {
    return json(status, null, HttpHeaders.EMPTY);
  }

  /**
   * The 4xx status of a Spring MVC client error (missing parameter, unsupported media type, type
   * mismatch), or null if the exception is not one: those are not unexpected errors (§10).
   */
  static HttpStatus clientError(Exception e) {
    if (e instanceof TypeMismatchException) {
      return HttpStatus.BAD_REQUEST;
    }
    if (e instanceof ErrorResponse response && response.getStatusCode().is4xxClientError()) {
      return HttpStatus.valueOf(response.getStatusCode().value());
    }
    return null;
  }

  static HttpHeaders allow(java.util.Set<HttpMethod> methods) {
    HttpHeaders headers = new HttpHeaders();
    if (methods != null && !methods.isEmpty()) {
      headers.setAllow(methods);
    }
    return headers;
  }

  /** A page in the standard layout (banner, sidebar, footer) with the given status. */
  static ModelAndView page(String view, HttpStatus status) {
    ModelAndView page = new ModelAndView(view);
    page.setStatus(status);
    page.addObject("correlationId", correlationId());
    LayoutAttributes.addTo(page.getModel());
    return page;
  }

  /** Logs the failure with its correlation ID (in the MDC); the user never sees the detail. */
  static void logUnexpected(Logger log, HttpServletRequest request, Exception e) {
    log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), e);
  }
}
