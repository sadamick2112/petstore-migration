package com.example.petstore.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Money scales to the currency's fraction digits with HALF_EVEN (design-spec §7, ADR-0017). */
class MoneyTests {

  @ParameterizedTest
  @CsvSource({
    "16.5, USD, 16.50",
    "16.505, USD, 16.50",
    "16.515, USD, 16.52",
    "1951, JPY, 1951",
    "1950.5, JPY, 1950",
    "1951.5, JPY, 1952",
    "142, CNY, 142.00",
    "0.125, CNY, 0.12"
  })
  void scalesToTheCurrencyWithHalfEven(String amount, String currency, String expected) {
    Money money = Money.of(amount, currency);

    assertThat(money.amount()).isEqualTo(new BigDecimal(expected));
    assertThat(money.amount().scale()).isEqualTo(new BigDecimal(expected).scale());
    assertThat(money.currency()).isEqualTo(Currency.getInstance(currency));
  }

  @Test
  void theCanonicalConstructorAlsoScales() {
    Money money = new Money(new BigDecimal("5"), Currency.getInstance("USD"));

    assertThat(money.amount()).hasToString("5.00");
  }

  @Test
  void equalAmountsInTheSameCurrencyAreEqualWhateverTheInputScale() {
    assertThat(Money.of("16.5", "USD")).isEqualTo(Money.of("16.50", "USD"));
  }

  @Test
  void plusAddsAtTheCurrencyScale() {
    assertThat(Money.of("16.50", "USD").plus(Money.of("10.00", "USD")))
        .isEqualTo(Money.of("26.50", "USD"));
  }

  @Test
  void plusRejectsAnotherCurrency() {
    Money usd = Money.of("1", "USD");
    Money jpy = Money.of("1", "JPY");

    assertThatThrownBy(() -> usd.plus(jpy))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("USD")
        .hasMessageContaining("JPY");
  }

  @ParameterizedTest
  @CsvSource({
    "16.50, USD, 3, 49.50",
    "1951, JPY, 2, 3902",
    "142, CNY, 0, 0.00",
    "10.00, USD, -1, -10.00"
  })
  void timesMultipliesByTheQuantity(String amount, String currency, int quantity, String expected) {
    assertThat(Money.of(amount, currency).times(quantity)).isEqualTo(Money.of(expected, currency));
  }

  @Test
  void rejectsMissingParts() {
    assertThatNullPointerException().isThrownBy(() -> new Money(null, Currency.getInstance("USD")));
    assertThatNullPointerException().isThrownBy(() -> new Money(BigDecimal.ONE, null));
    assertThatNullPointerException().isThrownBy(() -> Money.of("1", "USD").plus(null));
  }

  @Test
  void rejectsAnUnknownCurrencyCodeOrNumber() {
    assertThatThrownBy(() -> Money.of("1", "XXQ")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Money.of("one", "USD")).isInstanceOf(NumberFormatException.class);
  }
}
