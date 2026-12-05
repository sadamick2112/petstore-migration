# ADR-0012: Password hashing and registration rules

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-13, AUD-14; open question 15; `signon.md`

## Context
Legacy passwords are stored in plaintext and compared with `String.equals`; a null password causes an NPE (AUD-13).
Rules (AUD-14): password has no minimum length and a maximum of 25 characters; username has a maximum of 25
characters, must not contain `%` or `*`, and is not checked for empty. The confirmation field `j_password_2` is read
but never compared.

## Options considered
1. **BCrypt, confirmation check, no new minimum length (chosen).**
2. The same, plus a minimum length of 8 for new registrations. A sign-up deviation.

## Decision
- Passwords are stored as BCrypt hashes (Spring Security `PasswordEncoder`). Seed users are hashed in the seed
  migration (ADR-0005) (AUD-13: Fix).
- Registration rejects an empty username, an empty password, and a confirmation that does not match, re-rendering the
  form with a field error (AUD-14: Fix).
- Kept rules: username at most 25 characters with no `%` or `*`; password at most 25 characters; no minimum length
  (AUD-14: Preserve).
- Passwords are never logged or included in `toString` (ADR-0014).
- **Follow-up:** lockout and rate limiting (ADR-0009).

## Consequences
- Contract tests: **parity** for the kept limits and for the demo users signing in with their demo passwords.
  **Deviation** (ADR-0012) for the empty and confirmation-mismatch checks.
- The 25-character maximum is far under BCrypt's 72-byte input limit, so no truncation issue arises.

## Addendum (2026-12-05): outcome of a kept-rule violation
In legacy a username over 25 characters or containing `%`/`*`, or a password over 25 characters, throws
`CreateException`. `CreateUserEJBAction` turns it into `DuplicateAccountException`, so the user sees
`duplicate_account.screen` (`signon.md` §2). Options offered: (1) **all registration rule failures re-render the form
with a field error (chosen)**; (2) keep `duplicate_account.screen` for the kept rules. `duplicate_account.screen` is now
shown only for a username that already exists. Contract tests: **deviation** (ADR-0012) for the re-rendered form; the
limits themselves stay **parity**.
