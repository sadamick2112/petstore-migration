# ADR-0024: MongoDB stretch goal as a branch spike

- **Status:** Accepted, amended 2026-12-06 (see Addendum)
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-32; ADR-0005, ADR-0007

## Context
The brief has an optional stretch goal: a document database. The technology guide described a `mongo` profile with
order and inventory collections, but petstore persists neither orders (AUD-32) nor inventory (AUD-36). In the
interview the owner first chose a spike that includes order history, which conflicts with AUD-32. On review the owner
**deferred** that decision until the spike starts. The main app does not persist orders either way (AUD-32).

## Options considered
Approach:
1. A `mongo` profile in the main app after all slices, with the same contract suite on both profiles.
2. **A time-boxed spike on a separate branch (chosen).**
3. Drop it.

Scope:
1. Only what the relational app stores.
2. Catalog plus an order-history collection, limited to the spike. **Deferred to the start of the spike.**

## Decision
- The spike runs on its own branch, after the relational slices are done, and is time-boxed.
- It covers the `catalog` module (with per-locale details embedded). Spring Data MongoDB and Testcontainers are used
  only on that branch.
- **Deferred:** whether the spike also includes an order-history collection fed by an `OrderPlaced` listener. It is
  decided at the start of the spike and recorded as an addendum to this ADR.
- The main build never depends on Docker or MongoDB. Module repository interfaces stay the swap point.
- If order history is included, it is a spike-only deviation from AUD-32. Merging it into the main app would need a
  new ADR and new FRs.
- The result is written up as an addendum to this ADR (what worked, effort, recommendation).

## Consequences
- No MongoDB dependency in the main `pom.xml`. The technology guide lists MongoDB as Optional (spike).
- Customer, signon, the order-ID counter and the event registry stay relational-only unless a later ADR extends the
  spike.

## Addendum (2026-12-06): decisions at the start of the spike (T-MONGO-SPIKE)
Owner decisions, taken before any spike code was written:
- **Order history: not included.** The spike covers the `catalog` only. No `orderHistory` collection and no
  `OrderPlaced` listener. AUD-32 is unchanged on every branch.
- **"Time-boxed" means optional, not a fixed duration.** The MongoDB migration is the brief's "extra credit". It is
  done only if time remains after the JDK/Spring Boot migration, and has no fixed time limit.
- **Branch:** `spike/mongodb`. `main` is not changed by the spike.
- **How the locked contract tests run on MongoDB** (no edit to `contract/**`):
  - `./mvnw verify -Pmongo` runs the `catalog`-tagged contract tests, and the Docker-backed spike tests (tag
    `mongo`), with the system property `spring.profiles.include=mongo`. `ContractTestBase` keeps `@ActiveProfiles("test")`.
  - A test-scope `ContextCustomizerFactory`, registered in `src/test/resources/META-INF/spring.factories` (outside
    `contract/`), adds a MongoDB Testcontainer with `@ServiceConnection` to every test context where `mongo` is active.
  - A Flyway `afterMigrate` callback (`mongo` with `dev` or `test`) drops and reloads the catalog collections. The
    locked `FlywayResetExtension` runs `clean` + `migrate` before each class, so MongoDB is reset per class with it.
  - The default `./mvnw verify` stays H2-only and needs no Docker. The `mongo`-tagged tests are excluded there.
- **Seed: a generated JSON file.** `scripts/make_mongo_seed.py` generates
  `app/src/main/resources/db/mongo/catalog-seed.json` once from `V10_1__catalog_seed.sql`, in MongoDB Extended JSON
  (prices as `$numberDecimal`, so the scale is kept). The JSON is committed on the branch. The owner accepted the risk
  that the two sources drift apart. The default build carries a drift test: it compares the JSON with the H2 tables
  that Flyway loads from V10_1.

Details that follow from the decisions above and design-spec §14 (no new behavior):
- Dependencies, on the branch only, all versions from the Spring Boot 3.5 BOM:
  - `spring-boot-starter-data-mongodb`;
  - test scope: `spring-boot-testcontainers` and `org.testcontainers:mongodb`.
- The test container image is `mongo:8.0`.
- Outside the `mongo` profile, MongoDB auto-configuration is excluded, so the H2 app never opens a MongoDB client.
- The MongoDB implementation is a `@Primary @Profile("mongo")` class in `catalog.internal` that implements the existing
  `CatalogRepository` interface. `DefaultCatalogService` and everything above it are unchanged.
- Item rows need the product name, which §14 keeps in `products`. Item reads look the product up by `productId`, and
  search uses an aggregation with `$lookup`. An item is visible in a locale only if its product has details in that
  locale, as with the SQL join.
- The keyword-to-regex rule follows the relational search, which uses H2 `LIKE` with its default escape character `\`:
  `%` → `.*`, `_` → `.`, `\x` → literal `x`, everything else quoted.
