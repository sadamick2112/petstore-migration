package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** The card key rule of ADR-0013 addendum: standard Base64 of exactly 32 bytes (NFR-11). */
class CardKeyTests {

  /** A labeled test-only key: 32 bytes 0..31, not a real secret. */
  private static final String TEST_KEY =
      Base64.getEncoder()
          .encodeToString(
              java.util.stream.IntStream.range(0, 32)
                  .collect(
                      java.io.ByteArrayOutputStream::new,
                      (out, b) -> out.write(b),
                      (a, b) -> a.write(b.toByteArray(), 0, b.size()))
                  .toByteArray());

  @Test
  void parsesBase64Of32Bytes() {
    assertThat(CardKey.parse(TEST_KEY).bytes()).hasSize(32).startsWith((byte) 0, (byte) 1);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   ", "\t"})
  void aMissingOrBlankKeyIsRejected(String value) {
    assertThatThrownBy(() -> CardKey.parse(value))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("PETSTORE_CARD_KEY")
        .hasMessageContaining("missing");
  }

  @Test
  void aKeyThatIsNotBase64IsRejectedWithoutShowingIt() {
    String notBase64 = "this is *not* base64 !!";

    assertThatThrownBy(() -> CardKey.parse(notBase64))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Base64")
        .hasMessageNotContaining(notBase64);
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 16, 24, 31, 33, 64})
  void aKeyOfAnotherLengthIsRejectedWithoutShowingIt(int length) {
    String key = Base64.getEncoder().encodeToString(new byte[length]);

    assertThatThrownBy(() -> CardKey.parse(key))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("32 bytes")
        .hasMessageNotContaining(key);
  }

  @Test
  void toStringNeverShowsTheKey() {
    assertThat(CardKey.parse(TEST_KEY).toString()).doesNotContain(TEST_KEY).contains("****");
  }
}
