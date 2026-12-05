# ADR-0010: Protected pages and path matching

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-3, AUD-4, AUD-5, AUD-6, AUD-27; open question 12; `signon.md`

## Context
Legacy protection is an allow-list of four exact URLs in `signon-config.xml`: `customer.screen`, `customer.do`,
`enter_order_information.screen` and `signon_welcome.screen`. `web.xml` has no security constraint, and the parsed
roles are never checked (AUD-3).
- The filter compares the whole path, but WAF routes on the last segment, so `/petstore/x/customer.screen` bypasses
  sign-on (AUD-4).
- `order.do` is not protected; the order `userId` may be null (AUD-5).
- `update_customer.screen`, the account edit form, is not protected, although the `customer.do` it posts to is
  (AUD-6).
- No URL takes an account or order ID; customer data is always looked up by the session user (AUD-27).

## Options considered
1. **The legacy four URLs, plus `order.do` and `update_customer.screen` (chosen).**
2. The legacy four only, with normalized matching. Order submission and the edit form stay unprotected.

## Decision
- Pages that require sign-on: `customer.screen`, `customer.do`, `enter_order_information.screen`,
  `signon_welcome.screen` (AUD-3: Preserve), plus `order.do` (AUD-5) and `update_customer.screen` (AUD-6).
- An unauthenticated request to any of them goes to `signon.screen`, then returns to the original page (Preserve).
- Rules are Spring Security request matchers on the normalized servlet path, and controllers map only exact paths,
  so `/x/customer.screen` and other unknown nested paths return 404 (AUD-4: Fix).
- The matching REST endpoints follow the same rules (ADR-0004).
- Identity comes only from the authenticated principal; no URL takes an account or order ID (AUD-27: Preserve).

## Consequences
- Contract tests: **parity** for the four legacy URLs and the redirect-and-return flow. **Deviation** (ADR-0010) for
  `order.do`, `update_customer.screen` and nested-path 404s.
