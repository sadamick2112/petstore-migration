package com.example.petstore.shared;

import java.util.Currency;
import java.util.Locale;
import java.util.Map;

/** The currency of each supported locale (design-spec §7, ADR-0017). */
public final class Currencies {

  private static final Map<Locale, Currency> BY_LOCALE =
      Map.of(
          Locale.of("en", "US"), Currency.getInstance("USD"),
          Locale.of("ja", "JP"), Currency.getInstance("JPY"),
          Locale.of("zh", "CN"), Currency.getInstance("CNY"));

  private Currencies() {}

  /**
   * Returns the currency of the locale.
   *
   * @throws IllegalArgumentException if the locale is not one of en_US, ja_JP and zh_CN
   */
  public static Currency forLocale(Locale locale) {
    Currency currency = BY_LOCALE.get(locale);
    if (currency == null) {
      throw new IllegalArgumentException("No currency for locale " + locale);
    }
    return currency;
  }
}
