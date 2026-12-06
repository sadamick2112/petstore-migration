package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;

/** An anonymous call to a protected endpoint under /api gets 401 JSON (design-spec §9). */
class ApiAuthenticationEntryPointTests {

  @Test
  void answers401WithTheErrorBodyAndNoDetail() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();
    MDC.put("correlationId", "cid-1");
    try {
      new ApiAuthenticationEntryPoint()
          .commence(
              new MockHttpServletRequest(),
              response,
              new InsufficientAuthenticationException("secret detail"));
    } finally {
      MDC.remove("correlationId");
    }

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentType()).startsWith("application/json");
    assertThat(response.getContentAsString())
        .isEqualTo("{\"status\":401,\"error\":\"Unauthorized\",\"correlationId\":\"cid-1\"}");
  }

  @Test
  void leavesOutTheCorrelationIdWhenThereIsNone() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    new ApiAuthenticationEntryPoint()
        .commence(
            new MockHttpServletRequest(), response, new InsufficientAuthenticationException("x"));

    assertThat(response.getContentAsString())
        .isEqualTo("{\"status\":401,\"error\":\"Unauthorized\"}");
  }

  @Test
  void apiPathsAreTheOnesUnderApiOfTheContext() {
    assertThat(SecurityConfig.isApi("/petstore/api/v1/account", "/petstore")).isTrue();
    assertThat(SecurityConfig.isApi("/petstore/customer.do", "/petstore")).isFalse();
    assertThat(SecurityConfig.isApi("/petstore/x/api/v1", "/petstore")).isFalse();
  }
}
