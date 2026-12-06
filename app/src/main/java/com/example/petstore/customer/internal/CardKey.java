package com.example.petstore.customer.internal;

import java.util.Base64;

/**
 * The AES-256 key for card numbers (ADR-0013 addendum): standard Base64 of exactly 32 bytes, from
 * {@code PETSTORE_CARD_KEY}. A missing, blank, non-Base64 or wrong-length value stops startup. The
 * messages never show the value, and {@link #toString()} never shows the bytes (NFR-11, NFR-13).
 *
 * @param bytes the 32 key bytes
 */
record CardKey(byte[] bytes) {

  static final int LENGTH = 32;

  /** Parses the configured value, or throws {@link IllegalStateException} naming the rule. */
  static CardKey parse(String value) {
    if (value == null || value.isBlank()) {
      throw new IllegalStateException(
          "PETSTORE_CARD_KEY is missing: set it to the Base64 of 32 random bytes"
              + " (for example from `openssl rand -base64 32`)");
    }
    byte[] decoded;
    try {
      decoded = Base64.getDecoder().decode(value.trim());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("PETSTORE_CARD_KEY is not valid standard Base64");
    }
    if (decoded.length != LENGTH) {
      throw new IllegalStateException(
          "PETSTORE_CARD_KEY must be the Base64 of exactly " + LENGTH + " bytes");
    }
    return new CardKey(decoded);
  }

  @Override
  public String toString() {
    return "CardKey[bytes=****]";
  }
}
