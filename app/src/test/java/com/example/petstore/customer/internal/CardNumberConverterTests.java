package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** The JPA converter delegates to the cipher (ADR-0013, NFR-11). */
class CardNumberConverterTests {

  private final CardCipher cipher =
      new CardCipher(new CardKey(new byte[32]), length -> new byte[length]);
  private final CardNumberConverter converter = new CardNumberConverter(cipher);

  @Test
  void writesEncryptedBytesAndReadsThePlainNumber() {
    byte[] stored = converter.convertToDatabaseColumn("4111 1111 1111 1111");

    assertThat(Arrays.equals(stored, "4111 1111 1111 1111".getBytes())).isFalse();
    assertThat(converter.convertToEntityAttribute(stored)).isEqualTo("4111 1111 1111 1111");
  }

  @Test
  void nullStaysNull() {
    assertThat(converter.convertToDatabaseColumn(null)).isNull();
    assertThat(converter.convertToEntityAttribute(null)).isNull();
  }
}
