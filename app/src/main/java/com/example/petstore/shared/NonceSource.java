package com.example.petstore.shared;

/** Source of random nonces for AES-GCM (ADR-0013); a fixed test bean replaces it in tests. */
public interface NonceSource {

  byte[] next(int length);
}
