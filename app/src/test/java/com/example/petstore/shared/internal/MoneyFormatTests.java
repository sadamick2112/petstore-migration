package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.shared.Money;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Display uses the JDK currency format of the locale (design-spec §7, ADR-0017 addendum). */
class MoneyFormatTests {

  private final MoneyFormat format = new MoneyFormat();

  @ParameterizedTest
  @CsvSource({"16.50, USD, en, US, 16.50", "1951, JPY, ja, JP, 1,951", "142, CNY, zh, CN, 142.00"})
  void formatsTheAmountInTheLocaleStyleKeepingTheCurrencyScale(
      String amount, String currency, String language, String country, String digits) {
    String text = format.format(Money.of(amount, currency), Locale.of(language, country));

    assertThat(text).contains(digits);
  }

  @Test
  void formatsTheCurrencyOfTheMoneyNotOfTheLocale() {
    // A ja_JP page showing a USD amount keeps USD: the currency is fixed by the Money.
    String text = format.format(Money.of("16.50", "USD"), Locale.JAPAN);

    assertThat(text).contains("16.50").doesNotContain("JPY");
  }

  @Test
  void aNullMoneyIsAnEmptyString() {
    assertThat(format.format(null, Locale.US)).isEmpty();
  }
}
