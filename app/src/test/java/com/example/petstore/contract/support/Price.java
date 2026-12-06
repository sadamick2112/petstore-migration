package com.example.petstore.contract.support;

/**
 * A rendered price as the contract tests see it: the {@code data-amount} and {@code data-currency}
 * attributes of design-spec §7, as text. The display text itself is not asserted.
 *
 * @param amount {@code BigDecimal.toPlainString()} of the amount, e.g. {@code 16.50}
 * @param currency ISO 4217 code, e.g. {@code USD}
 */
public record Price(String amount, String currency) {}
