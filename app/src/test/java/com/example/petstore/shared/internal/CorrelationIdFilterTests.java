package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.ServletException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** One correlation ID per request in the MDC (NFR-15, ADR-0015). */
class CorrelationIdFilterTests {

  private final CorrelationIdFilter filter = new CorrelationIdFilter(() -> "cid-1");

  @Test
  void theIdIsInTheMdcDuringTheRequestAndRemovedAfter() throws Exception {
    List<String> seen = new ArrayList<>();
    MockFilterChain chain =
        new MockFilterChain() {
          @Override
          public void doFilter(
              jakarta.servlet.ServletRequest request, jakarta.servlet.ServletResponse response) {
            seen.add(MDC.get(CorrelationIdFilter.MDC_KEY));
          }
        };

    filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), chain);

    assertThat(seen).containsExactly("cid-1");
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }

  @Test
  void theIdIsRemovedWhenTheChainFails() {
    MockFilterChain chain =
        new MockFilterChain() {
          @Override
          public void doFilter(
              jakarta.servlet.ServletRequest request, jakarta.servlet.ServletResponse response)
              throws ServletException {
            throw new ServletException("boom");
          }
        };

    assertThatThrownBy(() ->
            filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), chain))
        .isInstanceOf(ServletException.class);
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }
}
