package com.example.petstore.signon.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/**
 * An anonymous call to a protected REST endpoint gets 401 with the {@code Error} body, not a
 * redirect or a forward to the sign-on form (design-spec §9, ADR-0004). The body carries no detail.
 */
class ApiAuthenticationEntryPoint implements AuthenticationEntryPoint {

  @Override
  public void commence(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
      throws IOException {
    response.setStatus(HttpStatus.UNAUTHORIZED.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    String correlationId = MDC.get("correlationId");
    String body =
        "{\"status\":401,\"error\":\"Unauthorized\""
            + (correlationId == null ? "" : ",\"correlationId\":\"" + escape(correlationId) + "\"")
            + "}";
    response.getWriter().write(body);
  }

  private static String escape(String value) {
    return value.replace("\\", "\\\\").replace("\"", "\\\"");
  }
}
