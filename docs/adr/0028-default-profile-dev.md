# ADR-0028: Default to the `dev` profile when no profile is set

- **Status:** Accepted
- **Date:** 2026-12-07
- **Deciders:** project owner
- **Related:** ADR-0005 (seed per profile), ADR-0013 (card key), ADR-0014 (secrets); design-spec §11

## Context
Someone trying the code may start it with no profile (`./mvnw spring-boot:run` or `java -jar …`). A run with no
profile on 2026-12-07 failed at startup with "Could not resolve placeholder 'PETSTORE_CARD_KEY'": `application.yml`
sets `petstore.card-key: ${PETSTORE_CARD_KEY}` with no default, and only `dev`, `test` and `prod` provide a key. With
the key set, the app would start on Spring Boot's default in-memory H2 with the schema only, because the demo catalog
and accounts are loaded only in `dev` and `test` (ADR-0005, AUD-60). The store would show no products and look broken.

The legacy app had no profiles: its first visitor loaded the demo data over HTTP (AUD-60), so it never started
empty.

## Options considered
1. **`spring.profiles.default: dev`, with a startup warning (chosen).** No profile runs exactly as `dev`.
2. Refuse to start without a profile, with a one-line message naming `dev`. Nothing runs by accident, but trying the
   app still needs an extra step.
3. A more prominent README note only. The confusing failure stays.

## Decision
- `application.yml` sets `spring.profiles.default: dev`. Spring applies it only when no profile is active, so any
  explicit profile (`dev`, `test`, `prod`, or another one such as `mongo`) turns it off.
- When the default is in use, `shared.internal.DemoProfileWarning` logs one WARN line at startup: the app runs with
  the demo catalog, demo accounts and the demo card key, and production must use `--spring.profiles.active=prod`.
- `prod` stays explicit and unchanged: it still needs `PETSTORE_DB_URL` and `PETSTORE_CARD_KEY` (ADR-0014).

## Consequences
- `./mvnw spring-boot:run` and `java -jar …` with no arguments start the demo store, with an H2 file in `./data/`
  relative to the working directory.
- **Risk:** a production deployment that forgets to set `prod` would run with demo data, the labeled demo card key and
  a local H2 file. The WARN line names this; deployments must set `prod` explicitly, as before.
- NFR-11 (a missing or malformed card key stops startup) still holds; the default profile carries the labeled demo
  key.
- Tests are unaffected: they set `test` explicitly, or build contexts that do not depend on a profile.
