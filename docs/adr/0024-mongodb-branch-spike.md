# ADR-0024: MongoDB stretch goal as a branch spike

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-32; ADR-0005, ADR-0007

## Context
The brief has an optional stretch goal: a document database. The technology guide described a `mongo` profile with
order and inventory collections, but petstore persists neither orders (AUD-32) nor inventory (AUD-36). In the
interview the owner first chose a spike that includes order history, which conflicts with AUD-32. On review the owner
**deferred** that decision until the spike starts. The main app does not persist orders either way (AUD-32).

## Options considered
Approach:
1. A `mongo` profile in the main app after all slices, with the same contract suite on both profiles.
2. **A time-boxed spike on a separate branch (chosen).**
3. Drop it.

Scope:
1. Only what the relational app stores.
2. Catalog plus an order-history collection, limited to the spike. **Deferred to the start of the spike.**

## Decision
- The spike runs on its own branch, after the relational slices are done, and is time-boxed.
- It covers the `catalog` module (with per-locale details embedded). Spring Data MongoDB and Testcontainers are used
  only on that branch.
- **Deferred:** whether the spike also includes an order-history collection fed by an `OrderPlaced` listener. It is
  decided at the start of the spike and recorded as an addendum to this ADR.
- The main build never depends on Docker or MongoDB. Module repository interfaces stay the swap point.
- If order history is included, it is a spike-only deviation from AUD-32. Merging it into the main app would need a
  new ADR and new FRs.
- The result is written up as an addendum to this ADR (what worked, effort, recommendation).

## Consequences
- No MongoDB dependency in the main `pom.xml`. The technology guide lists MongoDB as Optional (spike).
- Customer, signon, the order-ID counter and the event registry stay relational-only unless a later ADR extends the
  spike.
