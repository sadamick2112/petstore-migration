package com.example.petstore.cart.internal;

import com.example.petstore.cart.CartLine;
import com.example.petstore.shared.Money;
import java.util.Currency;
import java.util.List;

/** The only cart total calculation (FR-57, ADR-0017): purchasable lines, exact, at the scale. */
final class CartTotals {

  private CartTotals() {}

  static Money of(List<CartLine> lines, Currency currency) {
    Money total = new Money(java.math.BigDecimal.ZERO, currency);
    for (CartLine line : lines) {
      if (line.purchasable()) {
        total = total.plus(line.unitPrice().times(line.quantity()));
      }
    }
    return total;
  }
}
