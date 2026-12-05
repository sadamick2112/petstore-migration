# ADR-0017: Money as BigDecimal with per-currency scale

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-45, AUD-64; open question 22; ADR-0007, ADR-0018

## Context
- Prices are `decimal(10,2)` in the database but read as `double`. The cart subtotal is a `double` sum. The order
  total and line prices are `float`, written with `Float.toString`. There is no scale or rounding mode, so the cart
  and order totals can differ, and `float` loses precision on large JPY totals (AUD-45).
- Catalog text and prices are per locale, each in its own currency: for EST-1, 16.50 (en_US), 1951 (ja_JP), 142
  (zh_CN). Switching locale re-prices the cart. Currency formatting comes from `fmt:setLocale` (AUD-64).

## Options considered
1. **`BigDecimal` with the scale of the locale's currency (chosen).**
2. `BigDecimal` with scale 2 for every currency. JPY values would carry meaningless decimals.

Per-locale pricing:
1. **Preserve fully (chosen).**
2. Translated text, but a single currency (USD). A large deviation from the seed data.

## Decision
- Money is a `shared` value type: `BigDecimal` amount plus a `java.util.Currency`. The scale is the currency's default
  fraction digits (USD 2, JPY 0, CNY 2). Rounding is `RoundingMode.HALF_EVEN`, applied in one place.
- Locale → currency: en_US → USD, ja_JP → JPY, zh_CN → CNY.
- One total calculation (sum of list price × quantity per line, at the currency scale) is used by the cart page, the
  order and the order XML, so they can never differ (AUD-45: Fix).
- Seed prices are loaded at the currency scale.
- Per-locale catalog text, per-locale prices and locale-specific currency formatting are preserved. Switching locale
  re-prices the cart from that locale's rows (AUD-64: Preserve; ADR-0018).
- The order XML writes amounts as `BigDecimal.toPlainString()` at the currency scale (`16.50`, `1951`), not
  `Float.toString` (open question 22).

## Consequences
- Contract tests: **parity** for prices, totals and currency formatting shown to the user. **Deviation** (ADR-0017)
  for the XML amount format.
- The CNY scale of 2 matches the seed (`decimal(10,2)`). Whole-number legacy zh prices display as the legacy JSP
  formatter displayed them. The exact format per locale is pinned in `design-spec.md` from the legacy `fmt` usage.

## Addendum (2026-12-05): currency display is asserted by amount and currency code
Legacy formats prices with `<fmt:formatNumber type="currency">` under `fmt:setLocale` `en_US`, `ja_JP` or `zh_CN`
(`P/docroot/cart.jsp:47`, `ja/cart.jsp:49`, `zh/cart.jsp:49`). The symbols came from the JDK 1.4 locale data, which
the source cannot show. Options offered: pin Java 21 CLDR patterns, pin fullwidth `￥` for ja and zh, or **assert
amounts only (chosen)**.
- Display uses the JDK's currency formatting for the request locale (`NumberFormat.getCurrencyInstance`), with the
  currency fixed by the locale→currency map above.
- Every rendered price carries `data-amount` (plain string at the currency scale) and `data-currency` (ISO code).
  Contract tests assert those two attributes, never the symbol or grouping.
- This replaces the sentence "The exact format per locale is pinned in `design-spec.md`".

## Addendum (2026-12-05): which ADR the XML amount tests cite
The XML amount-format deviation is shared with ADR-0007. The tests (FR-65) cite **ADR-0007**. Tests for the single
total calculation (FR-57) cite this ADR.
