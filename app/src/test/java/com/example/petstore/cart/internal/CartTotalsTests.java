package com.example.petstore.cart.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.cart.CartLine;
import com.example.petstore.shared.Money;
import java.util.Currency;
import java.util.List;
import org.junit.jupiter.api.Test;

class CartTotalsTests {

  private static final Currency USD = Currency.getInstance("USD");
  private static final Currency JPY = Currency.getInstance("JPY");

  private static CartLine line(String id, int quantity, Money price) {
    return new CartLine(id, "P", "C", "", "name", quantity, price, price != null);
  }

  @Test
  void sumsQuantityTimesPriceExactly() {
    var lines =
        List.of(
            line("EST-1", 3, Money.of("16.50", "USD")),
            line("EST-13", 7, Money.of("12.50", "USD")));
    assertThat(CartTotals.of(lines, USD)).isEqualTo(Money.of("137.00", "USD"));
  }

  @Test
  void usesTheCurrencyScale() {
    var lines = List.of(line("EST-1", 3, Money.of("1951", "JPY")));
    assertThat(CartTotals.of(lines, JPY).amount().toPlainString()).isEqualTo("5853");
  }

  @Test
  void skipsLinesWithoutAPrice() {
    var lines = List.of(line("EST-1", 1, Money.of("16.50", "USD")), line("EST-15", 2, null));
    assertThat(CartTotals.of(lines, USD)).isEqualTo(Money.of("16.50", "USD"));
  }

  @Test
  void emptyIsZeroInTheCurrency() {
    assertThat(CartTotals.of(List.of(), USD)).isEqualTo(Money.of("0", "USD"));
    assertThat(CartTotals.of(List.of(), JPY).amount().toPlainString()).isEqualTo("0");
  }
}
