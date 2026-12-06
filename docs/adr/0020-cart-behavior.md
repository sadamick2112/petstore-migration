# ADR-0020: Cart behavior

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-31, AUD-37, AUD-42, AUD-43, AUD-48; open questions 7 and 20; `cart.md`

## Context
- `cart.empty()` clears an in-memory map in a stateful bean that does not take part in the transaction, so a later
  failure leaves an empty cart and no order (AUD-31).
- A single application-wide controller has a `synchronized handleEvent`; every event from every user goes through one
  lock (AUD-37).
- Quantity rules: a non-numeric or overflowing value becomes 0; 0 or less removes the line; "purchase" again resets the
  quantity to 1; no upper bound; the count shown is the number of distinct items (AUD-42).
- `cart.do?action=purchase&itemId=X` accepts any X. Rendering then throws an NPE and the cart bean is discarded
  (AUD-43, open question 20).
- Cart lines (and the order's `LineNum`) follow `HashMap` iteration order, which is undefined (AUD-48, open
  question 7).

## Options considered
- Line order (OQ7): **insertion order (chosen)**, sorted by item ID, or unspecified (tests assert contents only).
- Unknown item (AUD-43): **reject it and return 404 (chosen)**, or ignore it and show the cart with a message.
- The other findings were accepted as proposed, with a quantity cap of 999.

## Decision
- The cart is a session-scoped, serializable object in the `cart` module, and it lives for the session (AUD-59
  Preserve, see ADR-0019). It is kept across sign-on, and sign-off gives a fresh cart (ADR-0009).
- Lines keep **insertion order** (first time an item is added). Order line items and `LineNum` (`"0"`, `"1"`, …)
  follow the same order (AUD-48: Fix).
- Preserved rules: a quantity of 0 or less, or an invalid value, removes the line; adding an item again resets its
  quantity to 1; the count shown is the number of distinct items (AUD-42: Preserve).
- Quantity is capped at 999; a larger value is rejected with a field message and the line is unchanged
  (AUD-42: Fix).
- Adding an unknown item ID, or one not available in the current locale, leaves the cart unchanged and returns the
  localized 404 page (AUD-43: Fix).
- When the locale changes, lines are re-priced from that locale's rows (ADR-0017, ADR-0018).
- A cart line whose item has no row in the new locale (EST-15 after switching to ja_JP) stays in the cart and shows
  the **en_US text with no price**. It is marked as not purchasable in this locale. It is excluded from the total and
  from the order. The user can remove it or switch back to a locale that has it. If no purchasable line remains,
  checkout behaves as an empty cart (`cart_empty_order_error`). Decided 2026-12-05, after the interview (see
  Addendum).
- The cart is cleared only after the checkout transaction commits (AUD-31: Fix).
- No global lock: stateless services, a per-request transaction, and database constraints (AUD-37: Fix).

## Consequences
- Contract tests: **parity** for the add/remove/update rules and the distinct-item count. **Deviation** (ADR-0020) for
  insertion order, the 999 cap, the unknown-item 404, and keeping the cart after a failed checkout.
- The missing-locale cart line is a **deviation** (ADR-0020). Legacy behavior there is unconfirmed: `getItem` returns
  null and `getItems()` does not check for it, so rendering likely fails with an NPE, as in AUD-43 (`cart.md`
  open item 1).

## Addendum (2026-12-05): cart line missing in the new locale
Options offered: (1) en_US text and USD price, cart only; (2) en_US fallback everywhere in ja_JP with the USD price,
replacing ADR-0018's not-found rule; (3) **en_US text, not purchasable (chosen)**. Option 3 avoids mixing currencies
in one cart. The ja_JP item page, lists and search keep ADR-0018's not-found behavior; the en_US fallback applies only
to an existing cart line.

## Addendum (2026-12-05): which ADR the failed-checkout tests cite
"Keeping the cart after a failed checkout" is shared with ADR-0007. The tests (FR-66) cite **ADR-0007**.

## Addendum (2026-12-06): `CartLine` carries productId and categoryId (T-ORDER)
Raised in T-ORDER: each order line needs `categoryId` and `productId` (design-spec §5), but `order` may depend only on
`cart`, `customer` and `shared`, and `CartLine` held only `itemId`. Options offered: (1) **add `productId` and
`categoryId` to the public `CartLine` (chosen by the owner)**; (2) allow `order` → `catalog`; (3) a second public
view type on `CartService`. `DefaultCartService` already reads the `ItemView` that has both. The module map is
unchanged. `CartTotalsTests` (T-CART, one `new CartLine(...)` helper) was updated with the owner's approval.
