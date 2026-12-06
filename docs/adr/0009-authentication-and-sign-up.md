# ADR-0009: Authentication and sign-up with Spring Security

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-1, AUD-2, AUD-15, AUD-38, AUD-39; open questions 11 and 23; `signon.md`

## Context
Legacy sign-on is a custom `SignOnFilter` (`signon.md`):
- The form POSTs to `j_signon_check`. On success the session gets `j_signon=true` and the user is redirected to the
  saved original URL; on failure, to `signon_error.screen`.
- The session ID is not rotated at sign-on (session fixation, AUD-1).
- A second sign-on path exists through registration: the username stored in the session by `createuser.do` decides
  who is signed in after `createcustomer.do` (AUD-2, traced, not run).
- Sign-up takes two requests; abandoning between them leaves an orphan User (AUD-39, open question 11).
- Infrastructure failures in sign-up are also reported as a duplicate account (AUD-38).
- There is no lockout. Unknown user and wrong password show the same failure screen (AUD-15).
- With no saved original URL, `j_signon_check` calls `sendRedirect(null)` (open question 23).

## Options considered
Mechanism:
1. **Spring Security form login on the legacy URLs (chosen).**
2. Spring Security defaults (`/login`, `/logout`). The URLs would become a deviation.
3. Re-implement `SignOnFilter`. Re-creates the attack surface.

Sign-up:
1. **Keep the two screens, save atomically at step 2 (chosen).**
2. Keep the legacy two-step saves. Orphan users stay possible.
3. A single combined form. A screen-flow deviation.

No saved URL:
1. **Go to `main.screen` (chosen).**
2. Go to `signon_welcome.screen`.

## Decision
- Spring Security form login: login page `signon.screen`, processing URL `j_signon_check` (fields `j_username`,
  `j_password`), failure URL `signon_error.screen`, success returns to the saved request. Sign-off stays at
  `signoff.do` and keeps the legacy behavior: a new session that keeps the locale and has a fresh cart.
- The session ID is changed at authentication (AUD-1: Fix).
- Sign-up keeps both screens and URLs. `createuser.do` validates the username and password (ADR-0012) and holds them
  in the session **without saving**. `createcustomer.do` creates the User and the Customer in **one transaction**,
  then signs in exactly that new principal through the same `SecurityContext` mechanism. No session attribute
  decides identity (AUD-2, AUD-39: Fix).
- A duplicate username (unique constraint) still leads to `duplicate_account.screen` (AUD-38: Preserve).
  Infrastructure failures go to `general_error` (AUD-38: Fix).
- Unknown user and wrong password show the same `signon_error.screen` (AUD-15: Preserve).
  **Follow-up:** lockout and rate limiting are not legacy behavior and are out of scope.
- With no saved request, a successful sign-on goes to `main.screen` (open question 23).
- The `bp_signon` remember-username cookie is covered by ADR-0014.

## Consequences
- Contract tests: **parity** for the sign-on URLs, failure screen, return-to-original-page and the duplicate-account
  screen. **Deviation** (ADR-0009) for session rotation (not visible), atomic sign-up (no orphan user if the user
  abandons step 2), and the `main.screen` default.
- The identity a session represents comes only from Spring Security, which also closes AUD-27 (ADR-0010).

## Addendum (2026-12-05): FR-40 end state after a duplicate attempt
Raised by the contract-suite review (finding S4). After the AUD-2 sequence (`createuser.do` with a new name,
`createuser.do` with an existing name giving `duplicate_account.screen`, then `createcustomer.do`), the end state
was not specified. Options offered: (1) **signed on as the new user (chosen, owner)**; (2) pending registration
cleared, session anonymous; (3) either. Rule: a duplicate attempt does not replace or clear the pending
registration of the first name, so `createcustomer.do` creates and signs on that new user. The session never
becomes the existing user.
