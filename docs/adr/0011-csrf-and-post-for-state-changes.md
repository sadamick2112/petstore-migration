# ADR-0011: CSRF protection and POST for state-changing links

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-22; open question 10; ADR-0003, ADR-0004

## Context
The legacy app has no CSRF tokens. `MainServlet.doGet` calls `doPost`, so every action also works over GET. Add to
cart (`cart.do?action=purchase&itemId=`), remove from cart (`cart.do?action=remove&itemId=`) and sign-off
(`signoff.do`) are GET links (AUD-22, `waf.md`, `cart.md`).

## Options considered
1. **CSRF tokens everywhere; the three state-changing links become POST forms on the same paths (chosen).**
2. CSRF tokens on existing POST forms only; the GET links stay. Full method parity, but those actions remain
   forgeable.

## Decision
- Spring Security CSRF protection is on for all state-changing requests, HTML and REST (`X-CSRF-TOKEN` header for
  REST, ADR-0004).
- Add to cart, remove from cart, cart update and sign-off accept **POST only**, on the same paths and with the same
  parameters. In the templates they are small forms styled as links or buttons.
- Every form carries the CSRF token (Thymeleaf adds it automatically).
- Pure read screens (`*.screen`) stay GET. `changelocale.do` stays GET because it changes only the display locale
  (ADR-0018).
- GET on a POST-only action returns 405.

## Consequences
- Contract tests: **deviation** (ADR-0011) for the method change on these actions. Paths, parameters and resulting
  screens stay **parity**.
- Bookmarked or hand-typed "add to cart" GET links no longer work.
