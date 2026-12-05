# ADR-0014: Transport, cookies, secrets and sensitive logging

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-16, AUD-23, AUD-24, AUD-26

## Context
- There is no `transport-guarantee`, so passwords and card data travel over HTTP. Risk is High in production and Low
  for local use (AUD-23).
- The `bp_signon` "remember me" cookie holds the plain username for 31 days, with no Secure, HttpOnly or path
  setting. It only pre-fills the username field (AUD-16).
- DB and JMS credentials are inline in the vendor descriptor; the populate tool has hard-coded unused constants
  (AUD-24).
- `CreateUserEvent.toString()` includes the password (AUD-26).

## Options considered
Transport:
1. **TLS at the deployment or proxy as a follow-up; a `prod` profile hardens cookies and headers (chosen).**
2. HTTPS in embedded Tomcat with a locally generated self-signed certificate. Local setup friction.

The other three findings were accepted as proposed in the audit.

## Decision
- **Follow-up:** TLS terminates at the deployment or proxy (AUD-23).
- The `prod` profile sets Secure on session and `bp_signon` cookies, sends HSTS, and honors forwarded headers. Local
  `dev` runs plain HTTP (AUD-23: Fix).
- `bp_signon` keeps its name, its 31-day lifetime and its pre-fill-only role (it never authenticates). It gets
  HttpOnly, SameSite=Lax, Secure in `prod`, and the value is URL-encoded (AUD-16: Preserve + Fix).
- Credentials come from environment variables or a git-ignored `.env`. No credentials in code, config, tests, docs
  or commits. The legacy constants are not ported (AUD-24: Fix).
- Credentials, card numbers and full order XML are never logged or included in `toString`. Records that hold them
  override `toString` (AUD-26: Fix).

## Consequences
- Contract tests: **parity** for the cookie name, lifetime and pre-fill behavior; **deviation** (ADR-0014) for the
  cookie attributes.
- A unit test checks that sensitive records do not expose secrets in `toString`.
