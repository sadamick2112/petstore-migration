package com.example.petstore.catalog.internal;

import com.example.petstore.shared.Money;

/** Money on the wire: the amount as a string with the currency's scale, and the currency code. */
record MoneyBody(String amount, String currency) {

  static MoneyBody of(Money money) {
    return new MoneyBody(money.amount().toPlainString(), money.currency().getCurrencyCode());
  }
}
