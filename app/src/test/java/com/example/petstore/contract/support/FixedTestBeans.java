package com.example.petstore.contract.support;

import com.example.petstore.shared.CorrelationIdSupplier;
import com.example.petstore.shared.NonceSource;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Deterministic replacements for time, nonces and correlation IDs (design-spec §13; CLAUDE.md
 * determinism rules). The beans are {@code @Primary} and named apart from the production beans, so
 * they win without bean-definition overriding.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FixedTestBeans {

  /** design-spec §13: the clock is fixed at 2026-01-15T10:00:00Z. */
  public static final Instant INSTANT = Instant.parse("2026-01-15T10:00:00Z");

  /** design-spec §13: the clock's zone is UTC. */
  public static final ZoneOffset ZONE = ZoneOffset.UTC;

  /** design-spec §13: the correlation ID every request gets in tests. */
  public static final String CORRELATION_ID = "test-correlation-id";

  @Bean
  @Primary
  Clock fixedTestClock() {
    return Clock.fixed(INSTANT, ZONE);
  }

  /** Always the bytes {@code 0, 1, 2, …} (mod 256) of the requested length. */
  @Bean
  @Primary
  NonceSource fixedTestNonceSource() {
    return length -> {
      byte[] nonce = new byte[length];
      for (int i = 0; i < length; i++) {
        nonce[i] = (byte) i;
      }
      return nonce;
    };
  }

  @Bean
  @Primary
  CorrelationIdSupplier fixedTestCorrelationIdSupplier() {
    return () -> CORRELATION_ID;
  }
}
