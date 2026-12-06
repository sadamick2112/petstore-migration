package com.example.petstore.customer.internal;

import com.example.petstore.shared.NonceSource;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-GCM encryption of the card number (ADR-0013). The stored value is a 12-byte nonce from the
 * {@link NonceSource}, then the ciphertext with its 128-bit tag. Failure messages never include the
 * number (NFR-13).
 */
final class CardCipher {

  static final int NONCE_LENGTH = 12;
  static final int TAG_BITS = 128;
  private static final int TAG_LENGTH = TAG_BITS / 8;
  private static final String TRANSFORMATION = "AES/GCM/NoPadding";

  private final SecretKeySpec key;
  private final NonceSource nonces;

  CardCipher(CardKey key, NonceSource nonces) {
    this.key = new SecretKeySpec(key.bytes(), "AES");
    this.nonces = nonces;
  }

  /** Returns nonce + ciphertext + tag, or null for null. */
  byte[] encrypt(String plain) {
    if (plain == null) {
      return null;
    }
    try {
      byte[] nonce = nonces.next(NONCE_LENGTH);
      Cipher cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
      byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
      return ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array();
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("The card number could not be encrypted");
    }
  }

  /**
   * Reverses {@link #encrypt}; a wrong key or a changed value is an {@link IllegalStateException}.
   */
  String decrypt(byte[] stored) {
    if (stored == null) {
      return null;
    }
    if (stored.length < NONCE_LENGTH + TAG_LENGTH) {
      throw new IllegalStateException("The stored card number is too short to be valid");
    }
    try {
      Cipher cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(
          Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, stored, 0, NONCE_LENGTH));
      return new String(
          cipher.doFinal(stored, NONCE_LENGTH, stored.length - NONCE_LENGTH),
          StandardCharsets.UTF_8);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("The stored card number could not be decrypted");
    }
  }

  @Override
  public String toString() {
    return "CardCipher[key=****]";
  }
}
