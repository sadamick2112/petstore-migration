# ADR-0007: Order hand-off: Modulith event, publication registry, PurchaseOrder 1.1 XML at the edge

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-29, AUD-30, AUD-32, AUD-36, AUD-47, AUD-68, AUD-74; open questions 1, 2, 16, 22;
  `asyncsender.md`, `purchaseorder.md`, `xmldocuments.md`

## Context
At checkout, `OrderEJBAction` builds a `PurchaseOrder` and `AsyncSenderEJB` sends its PurchaseOrder 1.1 XML as a JMS
`TextMessage` to `jms/opc/OrderQueue`, consumed by OPC (AUD-68). OPC is out of scope.
- Petstore does **not** persist orders; the message is its only record (AUD-32).
- The send probably joins the container JTA transaction, but the source cannot confirm it (AUD-30, open question 16).
- Send, XML and create failures are swallowed. The cart is emptied and the user sees "order complete" (AUD-29).
- The order date is `new Date()` in the JVM default timezone (AUD-47).
- Petstore never checks or decrements inventory (AUD-36).
- The XML parsers have no XXE hardening (AUD-74).
- The exact XML bytes depend on the RI's transformer, and amounts use `Float.toString` (open question 22).

## Options considered
Transport:
1. **Spring Modulith application event with the JPA event publication registry (chosen).** No XA; the event is
   committed with checkout. A stub OPC listener records the hand-off. Can be externalized to a broker later.
2. Spring JMS with an embedded ActiveMQ Artemis broker. Closest to legacy; adds a broker and dependencies not in the
   design.
3. An event externalized to Kafka or RabbitMQ. Needs Docker and a broker with no consumer in scope.

Payload:
1. **A Java record internally; PurchaseOrder 1.1 XML at the OPC edge, validated against the legacy DTD (chosen).**
2. Record only, with the DTD as field guidance. A deviation from the OPC contract.

XML assertions (open question 22):
1. **Valid against the DTD, element values equal; amounts as BigDecimal plain strings at the currency scale
   (chosen).**
2. The same, with amounts formatted like `Float.toString`.

## Decision
- `order` publishes an `OrderPlaced` record event inside the checkout transaction. The Spring Modulith JPA event
  publication registry stores it until its listener completes, so the hand-off happens **only if checkout commits**
  (AUD-30: Fix mechanism, Preserve guarantee).
- An OPC adapter in `order` listens for `OrderPlaced`, serializes it to PurchaseOrder 1.1 XML (with the legacy DOCTYPE
  public ID, UTF-8) and records the document through a port (a stub implementation stores it for inspection). The XML
  is the external contract (AUD-68: Fix transport, Preserve contract).
- XML processing has external entities and DTD loading from the network disabled; the DTD is resolved from the
  classpath (AUD-74: Fix).
- Orders are not persisted as business records. Only the event publication registry holds the event until it is
  completed (AUD-32: Preserve; open question 2).
- Any checkout failure propagates: the transaction rolls back, no event is published, the cart is kept, and the user
  sees `general_error` (AUD-29: Fix; ADR-0015, ADR-0020).
- The order date comes from an injected `Clock` and a configured zone (`petstore.time-zone`, default `UTC`), still
  formatted `yyyy-MM-dd` (AUD-47: Fix).
- No stock check at checkout (AUD-36: Preserve).
- XML contract test: valid against the DTD and every element value as expected; whitespace and the declaration are
  not asserted. Amounts are written at the currency scale (`16.50`, JPY `1951`), not `Float.toString` (open
  question 22, ADR-0017).
- The card inside the order follows ADR-0008.

## Consequences
- Contract tests: **parity** for the XML structure and the "hand off only on commit" guarantee; **deviation**
  (ADR-0007) for the amount format and for failures that now show an error instead of a false success.
- Tests use Modulith `Scenario`/`PublishedEvents` and validate the XML against the legacy DTD.
- A real OPC can later consume the event through Modulith event externalization without changing `order`.

## Addendum (2026-12-05): asynchronous hand-off and what checkout failure covers
Raised by the Phase 3 design review (finding 3). Options offered: (1) **asynchronous in every profile, tests wait
(chosen)**; (2) synchronous in the `test` profile only.
- The OPC listener is an `@ApplicationModuleListener` (asynchronous, after commit, own transaction) in every profile.
  Tests wait for the outbox with Spring Modulith `Scenario` or Awaitility.
- "Any checkout failure" in the Decision means a failure **inside the checkout transaction** (ID allocation, cart
  read, event publication): rollback, no event, cart kept, `general_error`. A failure in the listener after commit
  does not reach the user. The publication stays incomplete and is resubmitted on restart.
- Tests for the XML amount format (FR-65) and for keeping the cart after a failed checkout (FR-66) cite this ADR,
  not ADR-0017 or ADR-0020.

## Addendum (2026-12-06): illegal XML characters (T-ORDER review)
Free text with a character XML 1.0 cannot carry (a control character, a lone surrogate) would fail the DTD check in the
listener after the user has the confirmation, and the resubmission on restart would fail again. Decision (owner: fix): the
writer drops those characters from every text value. Tab, line feed, carriage return and supplementary characters are kept.
Also accepted by the owner: the stored event JSON keeps the addresses in plaintext and is not purged; the legacy DTDs are
copied into `app/src/main/resources/dtd/`.
