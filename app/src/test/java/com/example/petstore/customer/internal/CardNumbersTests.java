package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Masked display: {@code ****} + last 4 digits (FR-44, ADR-0013) and the format rule (FR-47). */
class CardNumbersTests {

  @ParameterizedTest
  @CsvSource({
    "123456789, ****6789",
    "4111 1111 1111 1111, ****1111",
    "5500-0000-0000-0004, ****0004",
    "12, ****12"
  })
  void masksAllButTheLastFourDigits(String number, String masked) {
    assertThat(CardNumbers.mask(number)).isEqualTo(masked);
  }

  @ParameterizedTest
  @CsvSource(
      value = {"null", "''", "'  '"},
      nullValues = "null")
  void aMissingNumberHasNoMask(String number) {
    assertThat(CardNumbers.mask(number)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "4111111111111111, true",
    "4111 1111 1111 1111, true",
    "5500-0000-0000-0004, true",
    "123456789012, true",
    "1234567890123456789, true",
    "12345678901, false",
    "12345678901234567890, false",
    "12ab-34cd-56ef, false",
    "1234, false"
  })
  void formatIsTwelveToNineteenDigitsWithSpacesAndDashes(String number, boolean valid) {
    assertThat(CardNumbers.isValidFormat(number)).isEqualTo(valid);
  }
}
