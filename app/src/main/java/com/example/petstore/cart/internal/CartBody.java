package com.example.petstore.cart.internal;

import com.example.petstore.cart.CartLine;
import com.example.petstore.cart.CartView;
import com.example.petstore.shared.Money;
import java.util.List;

/** The {@code Cart} schema of design-spec §4. */
record CartBody(List<LineBody> lines, int count, MoneyBody total) {

  record LineBody(
      String itemId, String name, int quantity, MoneyBody unitPrice, boolean purchasable) {

    static LineBody of(CartLine line) {
      String name = line.attribute().isEmpty() ? line.name() : line.attribute() + " " + line.name();
      return new LineBody(
          line.itemId(), name, line.quantity(), MoneyBody.of(line.unitPrice()), line.purchasable());
    }
  }

  /** Money on the wire: the amount with the currency's scale, and the currency code. */
  record MoneyBody(String amount, String currency) {

    static MoneyBody of(Money money) {
      return money == null
          ? null
          : new MoneyBody(money.amount().toPlainString(), money.currency().getCurrencyCode());
    }
  }

  static CartBody of(CartView view) {
    return new CartBody(
        view.lines().stream().map(LineBody::of).toList(), view.count(), MoneyBody.of(view.total()));
  }
}
