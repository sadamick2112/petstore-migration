package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The production nonce source (ADR-0013: random only in production). */
class SecureRandomNonceSourceTests {

  private final SecureRandomNonceSource source = new SecureRandomNonceSource();

  @Test
  void returnsTheRequestedLength() {
    assertThat(source.next(12)).hasSize(12);
  }

  @Test
  void eachNonceDiffers() {
    assertThat(source.next(12)).isNotEqualTo(source.next(12));
  }
}
