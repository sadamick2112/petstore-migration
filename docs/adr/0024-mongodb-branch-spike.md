# ADR-0024: MongoDB stretch goal as a branch spike

- **Status:** Accepted, amended 2026-12-06 and 2026-12-07 (see the addenda; extended to account data 2026-12-07)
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

## Addendum (2026-12-07): extension to the account data and the order-ID counter (T-MONGO-EXT)
**Owner decisions:**
- extend the spike to the other tables, data only;
- the event registry stays on JPA/H2;
- keep FR-39 with MongoDB transactions;
- `-Pmongo` runs the contract tests of every slice.

This replaces the "Customer, signon, the order-ID counter … stay relational-only" consequence above, on
`spike/mongodb` only. `main` is untouched.

**Decision**
- **Collections** (on the `mongo` profile; design-spec §14):
  - `signonUsers` `{_id: username, passwordHash}`. `_id` makes the name unique and exact-match, as the primary key
    does. A duplicate insert is Spring's `DuplicateKeyException` on both stores, so it maps to the same
    `DuplicateUsernameException`.
  - `customers` `{_id: userId, status, familyName, …, cardNumberEnc: Binary, cardType, cardExpiry, preferredLanguage,
    favoriteCategory, myList, banner}`. The card number is encrypted with the same `CardCipher` (ADR-0013).
  - `counters` `{_id: "orderId", value}`. `findAndModify` with `$inc`, upsert and return-new gives 1, 2, 3, … as
    `order_id_seq` does. The format is unchanged (ADR-0006).
- **Swap points.** `SignonUsers` and `OrderIdAllocator` are already interfaces. The MongoDB classes implement them
  with `@Primary @Profile("mongo")`, as the catalog does. `CustomerRepository` is a `JpaRepository`, and `update()`
  relies on JPA dirty checking. So the customer module gets a `CustomerStore` interface (insert, find, save), with a
  JPA adapter over the existing repository and a MongoDB adapter. `CustomerEntity` keeps the business rules. A
  plain `CustomerRecord` carries its fields to and from MongoDB, and its `toString` hides the card number (NFR-13).
- **FR-39 stays atomic: MongoDB transactions.**
  - Sign-up writes two documents, so it needs a transaction. The signon and customer services use
    `@Transactional(transactionManager = AccountTransactions.MANAGER)` (`"accountTransactionManager"`, in `shared`).
  - Outside `mongo`, that name is an alias of Boot's JPA `transactionManager`, so nothing changes on H2.
  - On `mongo` it is a `MongoTransactionManager`. A second transaction manager makes Boot's JPA one back off, so the
    same configuration declares the JPA manager explicitly, as `@Primary`.
  - Checkout, the event registry and the catalog stay on the JPA manager.
  - The order-ID counter runs outside the MongoDB transactions. `MongoTemplate` joins only a native MongoDB
    transaction, so a failed checkout does not give an ID back, as with the sequence (NFR-17).
  - MongoDB transactions need a replica set. Testcontainers' `MongoDBContainer` already is one. The README's
    `docker run` adds `--replSet rs0` and a one-time `rs.initiate()`.
- **Demo data and reset.** Flyway callbacks in each module, on `mongo` with `dev` or `test`:
  - `afterClean` drops the module's collections. Clean is enabled only in `test`, where the locked
    `FlywayResetExtension` runs clean + migrate before each class.
  - `afterMigrate` inserts any missing demo users and customers from `db/seed/demo-accounts.yml`, as V30_1/V40_1 do.
  - So accounts and the counter reset per test class, and in `dev` they survive a restart, as with the H2 file.
- **Tests.**
  - `./mvnw verify -Pmongo` runs the `shared`, `catalog`, `cart`, `signon`, `customer` and `order` contract tests,
    unedited, plus the `mongo`-tagged tests. The `e2e` browser journeys are not run (`skipITs`), as before.
  - The default build stays H2-only and needs no Docker.

**Known difference (accepted for the spike):** H2 enforces the `customer` column lengths (`VARCHAR(255)`), and
MongoDB does not. No contract test covers values over these limits. The result addendum records it.

## Addendum (2026-12-07): extension result (T-MONGO-EXT)
**Outcome:** done. On `spike/mongodb`, with users, customers and the order-ID counter in MongoDB, `./mvnw clean
verify -Pmongo` ran 596 tests with 0 failures in 2 min 14 s. That covers the contract tests of every slice, unedited,
except the two `e2e` browser journeys, which run only under `-Pe2e`, and 19 new `mongo`-tagged tests. The default `./mvnw clean verify` ran 1016 tests, coverage gate met. Evidence: the
T-MONGO-EXT section of `docs/evidence/mongo-spike.txt`.

**What worked**
- **The red step proved the contract tests reach the new stores.** `-Pmongo` was first widened to every slice and run
  green on the old stores (577 tests). With throwing stubs in place of the three MongoDB classes, 140 of the 577
  failed, all in `signon`, `customer` and `order`.
- **FR-39 holds on MongoDB.** A sign-up whose customer insert fails leaves no user, because the two inserts share one
  MongoDB transaction. A taken name creates no customer.
- **ADR-0006 and NFR-17 hold.** The counter starts at 1 after a reset. It gives unique IDs to 8 threads × 25 calls,
  and it does not give an ID back when a JPA or a MongoDB transaction rolls back.
- **The reset needed no change to the locked tests.** Flyway `afterClean`/`afterMigrate` callbacks reset the new
  collections before each class: 49 resets and 50 clears of each account collection in one run.
- **A manual run** followed the README steps against a single-node replica set:
  - the demo accounts loaded once, and a restart added none;
  - a sign-up through the real forms stored the user and the customer, with the card only as 44 bytes of
    encrypted `Binary`;
  - the demo user signed on.

**Effort:** one working session after the owner's decisions. Production code: 18 files added or changed, 712 lines
added and 13 removed. Tests: 11 new files, 748 lines.

**Findings**
8. **Two transaction managers need an explicit primary.** Declaring the `MongoTransactionManager` makes Boot's JPA
   manager back off, so the `mongo` profile declares the JPA one itself. A name constant
   (`AccountTransactions.MANAGER`) on the two account services keeps H2 unchanged through an alias. In a real
   migration, where everything would move, there would be one manager and no alias.
9. **MongoDB transactions change how it is run.** Sign-up needs a replica set. A standalone container still serves
   the catalog and sign-on, but sign-up fails. With authentication on, a replica set also needs a key file, which
   the spike does not cover.
10. **H2's column lengths are not enforced on MongoDB.** On H2, a `customer` value over 255 characters fails the
    insert. The H2 FR-39 test relies on that to force a rollback. MongoDB stores the value. No contract test covers
    it. Before a merge, the limits should move into validation.
11. **The customer module needed its own store interface.** `CustomerRepository` was a `JpaRepository`, and updates
    relied on JPA dirty checking (finding 1 again). `CustomerStore` and `CustomerRecord` fixed that. The service now saves
    explicitly, and the entity gained `toRecord`/`fromRecord`.
12. **Test time.** `-Pmongo` now starts 6 containers, one per cached context, and takes about 2 min 14 s, against
    44 s for the catalog alone.

**Recommendation:** unchanged. Keep `main` relational and keep this branch as the extra-credit MongoDB path. A merge
would now also need the field-length validation (finding 10) and a decision on running MongoDB as a replica set
(finding 9). The Spring Modulith event registry would be the last table to move: it needs
`spring-modulith-starter-mongodb`, which the design does not name.

## Addendum (2026-12-07): second review (T-MONGO-EXT)
The reviewer agent approved the extension with changes and found no blockers. Owner decisions: fix the counter
type and the test-scope wording, document the data loss when the container stops, and record the concurrent
sign-up case as a known gap.

**Fixed**
- **Counter type.** `MongoOrderIdAllocator` read the counter with `getLong`, so a counter edited by hand as an Int32
  or a double (mongosh's default for a plain number) failed checkout with a raw `ClassCastException`. It now accepts
  any whole number and throws `OrderIdAllocationException` for anything else
  (`MongoOrderIdAllocatorStoredValueTests`, default build).
- **Test-scope wording.** `-Pmongo` runs the contract tests of the six slices but not the two `e2e` browser journeys,
  which run only under `-Pe2e` (on `main` too). The tasks entry, design spec, executive summary and README said
  "every slice" without that exception; they now state it.
- **Data loss on stop.** The README now says that stopping the `--rm` container deletes signed-up accounts and the
  order-ID counter, after which order IDs restart at `10011` and repeat, and shows a named volume to keep them.

**Known gaps (accepted for the spike)**
13. **Concurrent sign-up with the same name.** Inside a MongoDB transaction, the second of two simultaneous inserts of
    the same `_id` may fail with a transient write conflict rather than a duplicate-key error. `MongoSignonUsers`
    maps only `DuplicateKeyException` to `DuplicateUsernameException`, so that user could get the error page instead
    of the duplicate-account page. Not reproduced: the tests cover sequential sign-ups only. A merge would need a
    concurrency test and a mapping or retry for the write conflict.
14. **Leftover H2 account data.** On `mongo`, Flyway still creates the `signon_user`, `customer` and `order_id_seq`
    objects, and `V30_1`/`V40_1` still load the demo accounts into H2. Nothing reads them. H2 itself is still needed
    on `mongo` for the event registry and for the Flyway callbacks that seed and reset MongoDB.
15. **Reads open a MongoDB transaction.** `DefaultCustomerService.find` is `@Transactional(readOnly = true)` on the
    account manager, so each page for a signed-in user starts a MongoDB transaction to read the profile. Correct,
    but more work than a plain read.

The reviewer also reported that a reset counter would collide with an H2 order table. There is no such table
(`V50_0` creates only `order_id_seq` and `event_publication`); the real effect is the repeated IDs described above.

## Addendum (2026-12-07): an H2-free `mongo` profile (T-MONGO-NOH2)
**Input:** the owner asked to get rid of H2 for the spike. On `mongo`, H2 was still started for the Spring Modulith
event registry and for Flyway, whose callbacks seed and reset MongoDB, and it held unused account tables (gap 14).

**Owner decisions:**
- **Scope:** only the `mongo` profile goes H2-free. The default build on the branch stays H2, as on `main`.
- **Event registry:** it moves to MongoDB with `spring-modulith-starter-mongodb`, a new dependency, versioned by the
  Modulith 1.4.14 BOM.
- **Test reset:** a test-only `Flyway` adapter satisfies the locked `FlywayResetExtension`, which needs a `Flyway`
  bean and calls `clean()` then `migrate()`. The adapter fires the existing MongoDB seed callbacks and touches no
  database. The locked file does not change.
- **`MongoCatalogRepositoryParityTests` is retired.** It compared MongoDB with H2 in one context. Its 243-case result
  stays in the evidence; the catalog contract tests still run on MongoDB.

**Decision**
- On `mongo`, the DataSource, JPA, JPA repository, Flyway and Modulith JPA event auto-configurations are excluded.
  The H2-only beans (`JdbcSignonUsers`, `JpaCustomerStore`, `SequenceOrderIdAllocator`, the `V30_1`/`V40_1` demo
  migrations) are `!mongo`.
- One transaction manager on `mongo`: a `MongoTransactionManager` named `transactionManager`. The
  `accountTransactionManager` alias then points to it in every profile. Checkout runs in a MongoDB transaction, so
  the `OrderPlaced` publication is saved atomically with it (NFR-18). The order-ID counter stays outside any
  transaction (NFR-17).
- Seeding on `mongo & dev` runs from a startup runner that fires the same callbacks Flyway's `afterMigrate` fired.
  On `mongo & test`, an `afterClean` callback also empties the `event_publication` collection, as Flyway `clean`
  dropped the H2 table.

**Consequences:** this supersedes finding 8 (two transaction managers) and resolves gap 14 (leftover H2 data) on
this branch. The comparison with H2 is no longer re-run.

## Addendum (2026-12-07): H2-free `mongo` profile result (T-MONGO-NOH2)
**Outcome:** done. `./mvnw clean verify -Pmongo` ran 356 tests with 0 failures in 2 min 08 s: the 331 contract tests
of the six slices, unedited, and 25 `mongo`-tagged tests. The log has no Hikari, H2, Hibernate or Flyway line. The
default `./mvnw clean verify` ran 1029 tests, coverage gate met. Evidence: the T-MONGO-NOH2 section of
`docs/evidence/mongo-spike.txt`.

**What worked**
- **Modulith supplied the transaction manager.** `spring-modulith-starter-mongodb` registers a `MongoTransactionManager`
  named `transactionManager`, so `MongoTransactionsConfig` was deleted and the existing alias now covers every
  profile.
- **The locked reset needed no change.** The test-only `Flyway` subclass has no DataSource; its `clean()` and
  `migrate()` fire the same callbacks as before, plus one that empties `event_publication`. 49 resets ran.
- **A manual `dev,mongo` run** from an empty directory, against a replica set:
  - the catalog and the demo accounts loaded, and a restart added no accounts;
  - two checkouts across the restart got `10011` and `10012`;
  - both `OrderPlaced` publications were stored in MongoDB and completed;
  - no `data/` directory was created.

**Findings**
16. **The order event is now atomic with checkout on MongoDB.** On H2, the publication and the checkout shared the
    JPA transaction; on `mongo` they now share a MongoDB transaction. Catalog reads also run in (read-only) MongoDB
    transactions, as the service methods are `@Transactional`.
17. **Excluding auto-configuration is enough.** The H2-only beans needed `!mongo`; nothing else referred to JPA or
    JDBC. Spring Data MongoDB repository scanning is off (`repositories.type: none`), since only `MongoTemplate` is
    used.

This supersedes finding 8 (two managers) and resolves gap 14 on this branch. The comparison with H2
(`MongoCatalogRepositoryParityTests`, 243 cases, all equal) was retired by owner decision; its last result stays in
the evidence.

**Recommendation:** unchanged. The event registry was the last table; a merge would still need the field-length
validation (finding 10), a replica-set decision (finding 9) and a CI job with Docker.

## Addendum (2026-12-07): review of the H2-free `mongo` profile (T-MONGO-NOH2)
The reviewer agent approved with changes and found no blockers. Owner decision: take the recommendations.

**Corrections**
- **Finding 9 is corrected.** It said a standalone MongoDB "still serves the catalog and sign-on". On the H2-free
  profile every transaction is a MongoDB transaction. A manual run against a standalone `mongo:8.0` confirmed the
  app does not start at all: Spring Modulith's startup resubmission of unfinished publications
  (`republish-outstanding-events-on-restart`) reads them in a transaction and fails with "Transaction numbers are
  only allowed on a replica set member or mongos". The README, design spec and this ADR now say a replica set is
  required.

**Fixed**
- **Seeding before the web server.** `MongoDemoDataRunner` was an `ApplicationRunner`, which runs after Tomcat
  accepts requests. It is now a `SmartInitializingSingleton`; a manual run logged the catalog and account seeds before
  "Tomcat started".
- **Checkout atomicity is tested.** `MongoOrderEventTransactionTests` (`mongo`): an `OrderPlaced` published in a
  rolled-back `transactionManager` transaction leaves no document in `event_publication`; a committed one stores one
  document, which the hand-off completes.
- The reset callback's comment no longer claims registry indexes.

**Known gaps (accepted for the spike)**
18. **`prod,mongo` is not supported.** Seeding runs only with `dev` and in tests, so `prod,mongo` would start with an
    empty catalog. The README says so.
19. **The restart re-send is only partly verified.** The standalone run shows the startup lookup reads
    `event_publication` from MongoDB, and the manual runs show completed publications after a restart. No test
    leaves a publication incomplete and restarts the context.
20. **The test reset covers only collections that have a callback.** Flyway `clean` wiped the whole schema; the
    adapter clears the catalog, account, counter and `event_publication` collections. A new collection without an
    `afterClean` callback would keep its data between test classes. Callback order is Spring's list order, which
    does not matter today because the collections are independent.
