package com.example.petstore.shared;

import java.math.BigDecimal;
import java.util.Currency;

/**
 * An amount in one currency, scaled to the currency's fraction digits with {@code HALF_EVEN}
 * (design-spec §7, ADR-0017). Contract surface (design-spec §13): behavior arrives in T-SHARED.
 */
public record Money(BigDecimal amount, Currency currency) {

  public static Money of(String amount, String currencyCode) {
    throw new UnsupportedOperationException("Not implemented until T-SHARED");
  }

  public Money plus(Money other) {
    throw new UnsupportedOperationException("Not implemented until T-SHARED");
  }

  public Money times(int quantity) {
    throw new UnsupportedOperationException("Not implemented until T-SHARED");
  }
}
