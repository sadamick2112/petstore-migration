package com.example.petstore.shared.internal;

import com.example.petstore.shared.CorrelationIdSupplier;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/** Puts one correlation ID per request in the MDC for logs and error pages (NFR-15, ADR-0015). */
class CorrelationIdFilter extends OncePerRequestFilter {

  static final String MDC_KEY = "correlationId";

  private final CorrelationIdSupplier supplier;

  CorrelationIdFilter(CorrelationIdSupplier supplier) {
    this.supplier = supplier;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    MDC.put(MDC_KEY, supplier.get());
    try {
      chain.doFilter(request, response);
    } finally {
      MDC.remove(MDC_KEY);
    }
  }
}
