package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.shared.NonceSource;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** AES-GCM with a nonce from {@code NonceSource} (ADR-0013, NFR-11, NFR-26). */
class CardCipherTests {

  /** The fixed test nonce: bytes 0, 1, 2, ... (design-spec §13). */
  private static final NonceSource FIXED =
      length -> {
        byte[] nonce = new byte[length];
        for (int i = 0; i < length; i++) {
          nonce[i] = (byte) i;
        }
        return nonce;
      };

  private static CardKey key(int fill) {
    byte[] bytes = new byte[32];
    Arrays.fill(bytes, (byte) fill);
    return new CardKey(bytes);
  }

  private final CardCipher cipher = new CardCipher(key(7), FIXED);

  @Test
  void roundTripsTheCardNumber() {
    assertThat(cipher.decrypt(cipher.encrypt("4111 1111 1111 1111")))
        .isEqualTo("4111 1111 1111 1111");
  }

  @Test
  void roundTripsNonAscii() {
    assertThat(cipher.decrypt(cipher.encrypt("１２３４ 5678"))).isEqualTo("１２３４ 5678");
  }

  @Test
  void storesTheNonceThenTheCiphertextAndTag() {
    byte[] stored = cipher.encrypt("123456789");

    // 12-byte nonce + 9 bytes of plaintext + 16-byte tag.
    assertThat(stored).hasSize(12 + 9 + 16);
    assertThat(Arrays.copyOfRange(stored, 0, 12))
        .containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11);
  }

  @Test
  void withTheFixedNonceTheCiphertextIsDeterministic() {
    assertThat(cipher.encrypt("123456789")).isEqualTo(cipher.encrypt("123456789"));
  }

  @Test
  void theStoredBytesDoNotContainThePlainNumber() {
    byte[] stored = cipher.encrypt("123456789");

    assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("123456789");
  }

  @Test
  void aDifferentNonceGivesDifferentCiphertext() {
    CardCipher other = new CardCipher(key(7), length -> new byte[length]);

    assertThat(other.encrypt("123456789")).isNotEqualTo(cipher.encrypt("123456789"));
  }

  @Test
  void aWrongKeyCannotDecrypt() {
    byte[] stored = cipher.encrypt("123456789");

    assertThatThrownBy(() -> new CardCipher(key(8), FIXED).decrypt(stored))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageNotContaining("123456789");
  }

  @Test
  void aTamperedValueIsRejected() {
    byte[] stored = cipher.encrypt("123456789");
    stored[stored.length - 1] ^= 1;

    assertThatThrownBy(() -> cipher.decrypt(stored)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void aValueShorterThanNonceAndTagIsRejected() {
    assertThatThrownBy(() -> cipher.decrypt(new byte[10]))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void aNullPassesThroughAsNull() {
    assertThat(cipher.encrypt(null)).isNull();
    assertThat(cipher.decrypt(null)).isNull();
  }

  @Test
  void toStringNeverShowsTheKeyBytes() {
    assertThat(cipher.toString()).doesNotContain("7").contains("****");
  }
}
