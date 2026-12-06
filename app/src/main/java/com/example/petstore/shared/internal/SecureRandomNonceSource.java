package com.example.petstore.shared.internal;

import com.example.petstore.shared.NonceSource;
import java.security.SecureRandom;

/**
 * The production nonce source: {@link SecureRandom}. This is the one use of unseeded randomness
 * that ADR-0013 allows; tests replace the bean with a fixed one (CLAUDE.md determinism rules).
 */
class SecureRandomNonceSource implements NonceSource {

  private final SecureRandom random = new SecureRandom();

  @Override
  public byte[] next(int length) {
    byte[] nonce = new byte[length];
    random.nextBytes(nonce);
    return nonce;
  }
}
