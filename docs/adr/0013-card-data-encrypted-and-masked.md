# ADR-0013: Card data encrypted at rest and masked on screen

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-17, AUD-18; open question 13; `customer.md`

## Context
The customer's card number, type and expiry are stored in plaintext `VARCHAR(255)` columns, as are name, email, phone
and address (AUD-17). `customer.jsp` shows the full card number, and `edit_customer.jsp` puts the full number in the
input value (AUD-18). Petstore never sends the customer's card on an order (ADR-0008).

## Options considered
1. **Encrypt the card number at rest and mask it on screen (chosen).**
2. Store only the last 4 digits. Simplest, but the full number is gone.
3. Keep plaintext and the full display. Leaves a High finding open.

## Decision
- The card number is encrypted at rest with AES-GCM (JDK `javax.crypto`, no new dependency) through a JPA attribute
  converter in `customer`. Each value gets a random nonce stored with the ciphertext.
- The key comes from an environment variable (`PETSTORE_CARD_KEY`). Only the `test` profile, and the `dev` profile
  for local runs, use a clearly labeled demo key from configuration. The `prod` profile fails to start without the
  environment variable (ADR-0014).
- Account screens show the number masked as `****` + the last 4 digits (AUD-18).
- The edit form leaves the card number field empty, with the masked value as a hint. An empty field on submit means
  "keep the existing number"; a non-empty field replaces it.
- Card type and expiry, and the other contact fields, stay in plain columns (AUD-17 is scoped to the number).

## Consequences
- Contract tests: **deviation** (ADR-0013) for the masked display and the empty-means-keep edit rule.
- Nonces come from an injectable nonce source (a `SecureRandom`-backed bean in production). This ADR is the
  CLAUDE.md exception for unseeded randomness, limited to production. Contract and integration tests replace the
  nonce source with a fixed-value test bean, so ciphertext is deterministic in tests. Tests still assert on decrypted
  values and masked output, not on ciphertext. A fixed nonce is never allowed outside the `test` profile.
- Seed card numbers are encrypted when loaded (ADR-0005). Key rotation is a follow-up.
