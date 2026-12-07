# ADR-0024: MongoDB stretch goal as a branch spike

- **Status:** Accepted, amended 2026-12-06 and 2026-12-07 (see the addenda)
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
  *(Corrected 2026-12-07: Hibernate sends `escape ''`, so there is no escape character and `\` is quoted like
  anything else. See the review-fixes addendum.)*

## Addendum (2026-12-06): spike result (T-MONGO-SPIKE)
**Outcome:** done. On branch `spike/mongodb`, all 83 locked `catalog` contract tests pass on the `mongo` profile,
unedited, against a MongoDB Testcontainer. `./mvnw clean verify -Pmongo` ran 257 tests, 0 failures, in 44.6 s. The
default `./mvnw clean verify` stays H2-only and green: 996 tests, coverage gate met. Evidence:
`docs/evidence/mongo-spike.txt`.

**What worked**
- **The repository interface held as the swap point.** All the changes are in `catalog.internal` plus configuration.
  `DefaultCatalogService`, the controllers, the REST API and the other modules did not change.
- **The red step proved the contract tests really read MongoDB.** With a stub repository, 81 of the 83 failed with
  its `UnsupportedOperationException`.
- **A parity test compares both stores directly.** It runs every `CatalogRepository` method on MongoDB and on H2, side
  by side, in one context: 171 cases covering all categories, products and items in 4 locales (one of them absent),
  3 paging windows, and search keywords with `%`, `_`, `\%`, regex metacharacters and CJK. All equal.
- **The reset needed no change to the locked tests.** The Flyway `afterMigrate` hook made the locked
  `FlywayResetExtension` reset MongoDB too: 13 test classes, 13 resets, 17 seed loads (3 context starts, 13 resets
  and 1 explicit reload).

**Effort:** one working session after the owner's start decisions. About 440 lines of production Java and 740 lines
of tests, plus a 134-line seed generator with its tests. The seed is a 2,052-line generated JSON file. Two small fixes
came up along the way: a pom tag expression and one unit-test assertion.

**Findings**
1. **`CatalogRepository` is not persistence-neutral.** It extends Spring Data `Repository<CategoryDetailsEntity, …>`
   and carries JPQL `@Query` annotations. On `mongo` the JPA proxy is still created, and the MongoDB class wins
   through `@Primary`. A real migration should split it into a plain port with JPA and MongoDB adapters.
2. **The §14 document shape needs a join.** Item rows and search need the product name, which lives in `products`.
   That means a second read for item pages and a `$lookup` for search. Copying the product name into each item's
   details would remove the join, at the cost of keeping duplicates in step. That is harmless for a read-only
   catalog.
3. *(Corrected 2026-12-07, see the review-fixes addendum: there is no escape character.)*
   **The LIKE semantics had to be reproduced by hand.** The relational search inherits H2's default `LIKE` escape
   `\`. The regex rule mirrors it, and the parity test confirms `\%`. A trailing lone `\` is a literal backslash on
   MongoDB. The H2 result for that input was not compared.
4. **Ordering matches for the seed.** MongoDB's default binary string order equals H2's for the seed (parity green).
   It was not tested for characters outside the Basic Multilingual Plane.
5. **Catalog reads are outside any transaction on MongoDB.** `DefaultCatalogService`'s read-only `@Transactional`
   still opens a JPA transaction, but the MongoDB reads don't take part in it. That is acceptable for a read-only
   catalog, and it would matter for writes.
6. **Running the tests costs Docker.** Each distinct cached test context starts its own container (3 per run). The
   coverage gate is enforced only in the default build, because `-Pmongo` runs a subset. The MongoDB repository and
   loader are covered by the `-Pmongo` run, not by the default build's JaCoCo numbers.
7. **Seed drift has two guards:** `make_mongo_seed.py --check` and a drift test in the default build that compares the
   JSON with the H2 tables.

**Recommendation:** keep `main` relational and keep this spike as a separate branch that shows the extra-credit
MongoDB path. The catalog is small, relational and read-mostly, so MongoDB adds infrastructure without a functional
gain here. If it is ever merged, then first:
- make `CatalogRepository` a neutral port (finding 1);
- decide on product-name denormalization (finding 2);
- add a CI job with Docker for `-Pmongo`;
- write the new ADR this ADR requires.

**Running it locally:** start a MongoDB, then run
`PETSTORE_MONGODB_URI=mongodb://localhost:27017/petstore ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,mongo`.
If the variable is unset, `application-mongo.yml` falls back to `mongodb://localhost:27017/petstore`, which holds no
credentials. A smoke run with `dev,mongo` against a local `mongo:8.0` loaded the seed (5/16/28), and `category.screen`
for FISH rendered its products from MongoDB.

## Addendum (2026-12-07): review fixes (T-MONGO-SPIKE)
The reviewer agent approved the spike with changes (no blockers). The owner approved fixes 1–4 and the correction
of finding 3 below. Evidence: the "Review fixes" section of `docs/evidence/mongo-spike.txt`.

1. **No keywords.** `MongoCatalogRepository.search` returns no rows for an empty keyword list, as the empty SQL `OR`
   does on H2. Before, MongoDB rejected the query (`$or argument must be a non-empty array`). The service never
   passes an empty list, so no user could reach it.
2. **Finding 3 corrected: there is no LIKE escape character.** Hibernate sends `like ? escape ''` (seen with
   `show-sql`), so on the real H2 path a backslash is an ordinary character, and `%` and `_` are always wildcards.
   A direct probe of H2 2.3.232 with that clause confirms it. The earlier rule (H2's *default* escape `\`) was
   wrong. The `\%` parity case passed only because the seed has no backslash. New parity cases: `\`, `a\`, `h\`,
   `a\eb` and `\e`. The `\e` case failed in 3 locales before the fix. `CatalogDocuments.likeToRegex` now quotes a
   backslash like any other character, and the backslash rows of `CatalogDocumentsTests` follow the H2 rule.
3. **Coverage.** Finding 6 stands: the MongoDB repository and loader are not under the JaCoCo gate. The PR's
   "Not verified" section says so.
4. **README warning.** In `dev`, every start drops and reloads the three catalog collections at
   `PETSTORE_MONGODB_URI`. The README says to use a dedicated container, never a shared database.

**After the fixes:** `./mvnw clean verify -Pmongo` ran 329 tests, 0 failures, in 44.1 s; the parity test now has 243
cases. The default `./mvnw clean verify` ran 997 tests, coverage gate met.

Not done (reviewer nits, owner choice): the loader test that changes data and relies on the reload afterwards, the
`#` accepted by the locale pattern, and ordering outside the Basic Multilingual Plane (finding 4).
