package com.example.petstore.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Currency;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Locale to currency map (design-spec §7, ADR-0017). */
class CurrenciesTests {

  @ParameterizedTest
  @CsvSource({"en_US, USD", "ja_JP, JPY", "zh_CN, CNY"})
  void mapsEachSupportedLocale(String locale, String currency) {
    assertThat(Currencies.forLocale(Locale.of(locale.substring(0, 2), locale.substring(3))))
        .isEqualTo(Currency.getInstance(currency));
  }

  @Test
  void rejectsAnUnsupportedLocale() {
    assertThatThrownBy(() -> Currencies.forLocale(Locale.FRANCE))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
