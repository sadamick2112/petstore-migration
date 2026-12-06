package com.example.petstore.signon.internal;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code GET /api/v1/csrf}: the header name and token for state-changing API calls (FR-75). */
@RestController
class CsrfApiController {

  record CsrfBody(String headerName, String token) {}

  @GetMapping("/api/v1/csrf")
  CsrfBody csrf(CsrfToken token) {
    return new CsrfBody(token.getHeaderName(), token.getToken());
  }
}
