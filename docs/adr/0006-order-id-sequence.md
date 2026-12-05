# ADR-0006: Order ID from a database sequence, "1001"+n format

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-33, AUD-34, AUD-35; open questions 3 and 17 (`inventory.md` §7); `uidgen.md`

## Context
Legacy order IDs come from uidgen (`uidgen.md`, AUD-34):
- an unlocked read-modify-write counter, where two simultaneous first calls can collide;
- an `int` counter with no overflow handling;
- a table dropped on undeploy, so IDs repeat after a redeploy;
- the ID string is the prefix `"1001"` concatenated with the count, with no padding: `10011`, `10012`, …, `100110`.

The ID is allocated before the empty-cart check, so an empty-cart checkout probably burns an ID (AUD-33, open
question 17; depends on container behavior). If the uidgen lookup fails, an NPE gives HTTP 500 (AUD-35). The ID is
shown on `order_complete.screen` and written into the order XML.

## Options considered
1. **Keep the `"1001"+n` string, backed by a database sequence (chosen).**
2. A plain sequence number as the ID. Simpler, but a visible deviation on the confirmation screen and in the XML.

## Decision
- A database sequence (`order_id_seq`) starting at 1, increment 1, `bigint`. The order ID string is `"1001"` +
  the sequence value, unpadded (AUD-34: Fix storage, Preserve format).
- The sequence is in the Flyway schema, so it survives restarts and is never dropped.
- The empty-cart check runs before the ID is allocated (AUD-33: Fix). An empty cart still leads to the
  `cart_empty_order_error` screen (Preserve). This settles open question 17 for the new app; the legacy outcome
  stays unconfirmed.
- A failure to allocate an ID is a typed exception that the global handler renders as `general_error` (AUD-35: Fix,
  ADR-0015).
- Sequence values are never reused. A rolled-back checkout can leave a gap; IDs are unique, not gap-free.

## Consequences
- Contract tests: **parity** for the ID format (first order after a reset is `10011`). Tests reset the sequence per
  class (ADR-0022), so IDs are deterministic.
- **Deviation** (this ADR): an empty-cart checkout does not consume an ID. The legacy behavior was unconfirmed.
- The MongoDB spike would need its own counter (ADR-0024).
