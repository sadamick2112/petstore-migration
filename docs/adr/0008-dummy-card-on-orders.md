# ADR-0008: Dummy card on orders: keep it, fix the swapped fields, mask the number

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-19; open question 4; ADR-0007, ADR-0013

## Context
Every legacy order carries a hard-coded dummy card, not the customer's card. `OrderHTMLAction` builds it as
`new CreditCard("1234-2334","Duke Express","10/2001")`, but the constructor takes `(number, expiry, type)`. So the
emitted XML has `CardType=10/2001` and `ExpiryDate=Duke Express`. The order XML, card included, goes out as plain
text (AUD-19, `purchaseorder.md`).

The owner's note on AUD-19 ("must be encrypted and not plain text") was confirmed in the interview to mean the
**card number** in the hand-off, not user passwords (those are covered by ADR-0012).

## Options considered
1. **Keep the dummy card and put type and expiry in the right fields (chosen).**
2. Use the customer's stored card. A bigger deviation that puts real card data on the hand-off.
3. Keep it exactly as legacy, with the fields swapped.

Card number in the hand-off:
1. **Masked to the last 4 digits (chosen).**
2. No change (the note referred to passwords).

## Decision
- Every order still carries the dummy card: number `1234-2334`, type `Duke Express`, expiry `10/2001`.
- `CardType` is `Duke Express` and `ExpiryDate` is `10/2001`, as the DTD intends.
- The card number never travels or is stored in clear: the `OrderPlaced` event, the stored publication and the XML
  carry it masked to the last 4 digits (`****2334`).
- The customer's own card is never put on an order.

## Consequences
- Contract tests: **deviation** (ADR-0008) for the corrected field placement and for the masked number. The card
  element structure itself is parity.
- OPC (out of scope) would receive a masked number. This is acceptable because the card is a dummy.
