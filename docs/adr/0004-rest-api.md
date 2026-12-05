# ADR-0004: Thin REST API under /api/v1

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** ADR-0003, ADR-0009, ADR-0010, ADR-0011, ADR-0022

## Context
The legacy app is HTML only; there is no HTTP API (`inventory.md` §3). The technology guide listed "REST endpoints
for tests" as Proposed. A JSON API is new surface with no legacy counterpart, so it must be secured and tested like
the HTML screens.

## Options considered
Whether to have one:
1. HTML only. Contract tests drive the screens with MockMvc.
2. **A thin REST layer (chosen).** Stable JSON contracts for each slice's operations.

Scope and security:
1. **Mirror the slices under `/api/v1`, using the same session login (chosen).**
2. A read-only catalog API only.
3. Mirror the slices with stateless token auth. Two auth mechanisms to maintain.

## Decision
- JSON endpoints under `/api/v1` for catalog browse and search, cart, account, and checkout. Each module owns its
  endpoints (ADR-0002). They call the same module services as the HTML controllers, so behavior cannot diverge.
- They use the same session authentication (ADR-0009) and the same protection rules (ADR-0010): account and checkout
  endpoints require sign-on.
- State-changing requests need a CSRF token, sent in the `X-CSRF-TOKEN` header (ADR-0011).
- Errors return JSON with a correlation ID and no stack trace or exception text (ADR-0015).
- Money is serialized as a decimal string with the currency code (ADR-0017).

## Consequences
- **Deviation:** a new surface with no legacy equivalent. Its contract tests reuse the FR IDs of the behavior they
  expose and are tagged `deviation`, with ADR-0004 in the display name (ADR-0022).
- More code and more endpoints to secure. Exact paths and payloads are defined in `design-spec.md`.
