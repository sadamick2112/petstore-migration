# ADR-0026: Demo credential pre-fill only with the demo seed

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 3 design review)
- **Related:** ADR-0005, ADR-0012, ADR-0014; `signon.md` §6; `customer.md` §6

## Context
When there is no `bp_signon` cookie, `signon.jsp` pre-fills **both** the username and the password field with a demo
account (`P/docroot/signon.jsp:91-109`). `create_customer.jsp` comes pre-filled with demo contact and card values
(`customer.md` §6). No audit row or ADR covered this. Keeping it in every profile would render a demo password into
HTML in production.

## Options considered
1. **Pre-fill only when the demo seed is active (chosen).** A flag, `petstore.demo-prefill`, is `true` in `dev` and
   `test` and defaults to `false`. Contract tests run in `test`, so they stay parity.
2. Keep it in every profile. Full parity; a demo password appears in production HTML.
3. Drop it. A deviation with its own contract tests.

## Decision
- `petstore.demo-prefill` (boolean, default `false`). The `dev` and `test` profiles set it to `true`. `prod` never
  does.
- With the flag on, the sign-on form and the create-customer form are pre-filled with the legacy demo values, as in
  legacy. The values come from configuration and are labeled demo. They are never hard-coded in templates.
- With the flag off, those fields are empty. The `bp_signon` username pre-fill (ADR-0014) is unaffected.

## Consequences
- Contract tests: **parity** (the test profile has the flag on).
- An NFR and a unit test cover "flag off by default and in prod".
