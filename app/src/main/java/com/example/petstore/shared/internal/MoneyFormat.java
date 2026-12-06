package com.example.petstore.shared.internal;

import com.example.petstore.shared.Money;
import java.text.NumberFormat;
import java.util.Locale;

/** Display of {@link Money} with the JDK's currency format for the locale (ADR-0017 addendum). */
class MoneyFormat {

  String format(Money money, Locale locale) {
    if (money == null) {
      return "";
    }
    NumberFormat format = NumberFormat.getCurrencyInstance(locale);
    format.setCurrency(money.currency());
    int digits = money.currency().getDefaultFractionDigits();
    format.setMinimumFractionDigits(digits);
    format.setMaximumFractionDigits(digits);
    return format.format(money.amount());
  }
}
