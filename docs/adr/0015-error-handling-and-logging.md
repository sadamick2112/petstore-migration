# ADR-0015: Error handling and logging

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-10, AUD-11, AUD-50, AUD-51, AUD-52, AUD-53, AUD-54; open questions 14 and 18; `waf.md`

## Context
- An unknown `*.screen` echoes the screen name into HTML unescaped (AUD-10).
- `general_error.jsp` (en, ja, zh) prints the exception message unescaped and the full stack trace; it can also be
  reached directly (AUD-11).
- There is no `<error-page>`. The `GeneralFailureException` mapping names a missing class and a missing screen, so
  unmapped errors show the container's default page (AUD-51, open question 18; the RI output is unconfirmed).
- Exception-to-screen lookup iterates a `HashMap`, so match order is undefined. The working mappings are empty cart
  → `cart_empty_order_error`, duplicate account → `duplicate_account` (AUD-52).
- WAF swallows failures in action loading, flow handlers, `InsertTag` and session destroy (AUD-53).
- The cart drops a line silently when its catalog lookup fails (AUD-54).
- Logging is raw `System.out`/`System.err`/`printStackTrace` with no levels or correlation IDs (AUD-50).

## Options considered
1. **A global handler renders the localized `general_error` screen with a correlation ID, no stack trace (chosen).**
2. The Spring Boot default error view without a trace. Not localized, unlike any legacy screen.

The other findings were accepted as proposed in the audit.

## Decision
- A global `@ControllerAdvice` (HTML) and a JSON error handler (REST, ADR-0004) catch unmapped exceptions. HTML gets
  the localized `general_error` screen with a generic message and a correlation ID. No exception message or stack
  trace reaches the browser (AUD-11, AUD-51: Fix; an error page still exists: Preserve).
- Unknown screens and nested paths return a localized 404 page. The requested name is never echoed (AUD-10: Fix).
- Business exceptions map to screens by type, most specific first: empty cart → `cart_empty_order_error`, duplicate
  account → `duplicate_account` (AUD-52: Preserve screens, Fix ordering).
- Wiring is compile-time and fails fast at startup. Failures are never swallowed; they go to the handler (AUD-53: Fix).
- A cart line whose catalog lookup fails raises an error rather than disappearing (AUD-54: Fix). An item missing in
  the current locale is a defined case, not a failure (ADR-0018, ADR-0020).
- SLF4J with levels from `application.yml`. A request filter puts a correlation ID in the MDC and in the error page.
  No sensitive data in logs (ADR-0014) (AUD-50: Fix).

## Consequences
- Contract tests: **parity** for the two business error screens. **Deviation** (ADR-0015) for the generic error page
  and the 404 page (legacy showed a trace or the container default).
- Correlation IDs are random UUIDs in production. This ADR is the CLAUDE.md exception to "IDs come from a database
  sequence": a correlation ID is not a business identifier and is never stored as data. They come from an injectable
  supplier. Contract and integration tests replace it with a fixed-value test bean, so error pages and logs show a
  known correlation ID.
