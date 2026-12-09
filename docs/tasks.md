# Tasks — migration checklist

This file is the only place task status lives. Tick a task only when its "Done" list is fully met, and record it in
`plan-of-record.md`.

**Every task's "Done" includes:**
- the listed acceptance criteria;
- `cd app && ./mvnw spotless:apply && ./mvnw -q verify` green (result reported honestly);
- new unit tests for new code, written test-first;
- no edit to `contract/**` tests;
- the checkbox ticked here;
- a plan-of-record entry (what changed, files, test evidence, decisions).

**For each slice task:**
1. Remove its tag from `contract.pending` first. The list only shrinks (ADR-0022 addendum).
2. Run its contract tests and confirm they fail for the expected reason.
3. Then implement.
4. Finish with a short demo walkthrough in the plan-of-record entry, listing the links that are still dead because a
   later slice owns them.

## Order at a glance
`T-SCAFFOLD` → `T-TOOLING` + `T-BUNDLES` (+ `T-IMG-PROMPTS` any time) → `T-CT-BASE` → `T-CT-*` → `T-CT-APPROVE` →
`T-SHARED` → `T-CATALOG` → `T-CART` → `T-SIGNON` → `T-CUSTOMER` → `T-ORDER` → `T-CI` → `T-README` →
`T-EVIDENCE` → (`T-MONGO-SPIKE` → `T-MONGO-EXT` → `T-MONGO-NOH2`)

---

## Setup

- [x] **T-SCAFFOLD — Buildable skeleton**
  - **Goal:** an empty Spring Boot app with modules, profiles and quality gates, so later tasks only add code.
  - **Inputs:** design-spec §1, §9, §11, §12, §13 (contract surface); ADR-0001 + addendum, 0002, 0021, 0022, 0027.
  - **Acceptance:**
    1. `app/` Maven project with the wrapper, Java 21, Spring Boot 3.5.x, Spring Modulith 1.4.x, and only the
       dependencies of design-spec §12.
    2. Packages `shared`, `catalog`, `cart`, `signon`, `customer`, `order`, each with an `internal` package.
    3. `application.yml` with the `dev`, `test` and `prod` profiles and the keys of design-spec §11; `.gitleaks.toml`
       allowlisting the labeled demo files. (Owner decision 2026-12-05: the dev/test demo card-key values are
       deferred to T-CUSTOMER; the scaffold has only `petstore.card-key: ${PETSTORE_CARD_KEY}`.)
    4. A permit-all `SecurityFilterChain` in `signon.internal` with CSRF on.
    5. Spotless `check` bound to `verify`; `-Xlint:all -Werror`; JaCoCo configured with enforcement **off**.
    6. The `e2e` profile with Playwright, plus the `contract.e2e` include/exclude.
    7. `contract.pending` = `shared,catalog,cart,signon,customer,order`.
    8. The contract-surface types of design-spec §13 (signatures only).
    9. Nothing under `contract/`.
    10. Pinned Boot, Modulith and Flyway versions recorded in the plan of record. If Flyway needs a separate H2
        module, that is recorded too.
  - **Tests:** `ModularityTests`; a context-load test per profile (`prod` with test values for `PETSTORE_CARD_KEY`
    and `PETSTORE_DB_URL`); `./mvnw verify` and `./mvnw verify -Pe2e` both green.
  - **Depends on:** —

- [x] **T-TOOLING — Equivalence report and tag rules**
  - **Goal:** the report can show parity vs deviation and pending slices from real results (ADR-0022 + addenda).
  - **Inputs:** `scripts/equivalence_matrix.py`; the requirements header; design-spec §13 (names, FR → slice map).
  - **Acceptance:**
    1. The script reports parity and deviation counts.
    2. A deviation row passes only if its tests carry the row's ADR first. `[ADR-0004]` may follow it, and may
       appear alone only on a parity row.
    3. NFR rows are ignored.
    4. FRs whose slices are all still in `contract.pending` (read from `app/pom.xml` and the design-spec §13 map)
       are reported as "Pending", not as gaps.
    5. A tag meta-test (unit, outside `contract`) enforces exactly one of parity/deviation, one slice tag, and the
       display-name rules.
  - **Tests:** the script runs against fixture JUnit XML in `scripts/testdata/` (pass, fail, missing ADR, pending);
    the meta-test passes on an empty contract package.
  - **Depends on:** T-SCAFFOLD

- [x] **T-BUNDLES — Message bundles from legacy text**
  - **Goal:** one template set can render each locale's legacy text (ADR-0003, FR-19).
  - **Inputs:** `P/docroot/*.jsp`, `ja/`, `zh/`, `screendefinitions_*.xml` (read-only).
  - **Acceptance:**
    1. `messages.properties`, `messages_ja_JP.properties` and `messages_zh_CN.properties` (UTF-8) hold every visible
       string and screen title, keyed `<screen>.<element>`.
    2. Drift is kept as found (partly English ja titles).
    3. A per-locale text table in `app/src/test/resources/contract/text/` is produced for the contract tests.
    4. The new strings from design-spec §8 and §10 are in the base bundle only.
  - **Tests:** a unit test that every key in the ja and zh bundles exists in the base bundle and that no value is
    empty. (Owner decision 2026-12-05, ADR-0003 addendum: the exception is an element a locale does not have, which
    is empty by design; the allowed keys are listed with evidence in `i18n/empty-keys.tsv`.)
  - **Depends on:** T-SCAFFOLD

- [x] **T-IMG-PROMPTS — Image prompt list**
  - **Goal:** prompts for new same-subject images (ADR-0025 addendum).
  - **Inputs:** image file names in `P/docroot/images` (names and GIF header sizes only); seed `image` columns.
  - **Acceptance:** `docs/image-prompts.md` lists path, pixel size, subject (from seed text or the file name) and the
    shared house style for all 42 paths; no description of the originals.
  - **Tests:** a script check that the list's paths equal the legacy file names.
  - **Depends on:** —

- [x] **T-IMG-PLACEHOLDERS — Interim placeholder images** (owner request 2026-12-05, ADR-0025 addendum)
  - **Goal:** pages render real files at the 42 image paths before the owner's images exist.
  - **Acceptance:** `scripts/make_placeholder_images.py` writes a labeled placeholder GIF at every listed path and
    size into `app/src/main/resources/static/images/`, never opening a legacy image and never overwriting an owner
    image; `scripts/check_image_prompts.py --images` passes on the output.
  - **Tests:** `scripts/test_make_placeholder_images.py`.
  - **Depends on:** T-IMG-PROMPTS; Pillow installed by the owner.

- [x] **T-IMG-FISH1 — Angelfish image at the seed path** (owner decision 2026-12-05, ADR-0025 addendum)
  - **Goal:** the seed's `images/fish1.jpg` (Angelfish product) resolves to a real file.
  - **Acceptance:** an "Additions" row in `docs/image-prompts.md` (JPEG, 120x90, house style); the check script keeps
    additions apart from the legacy list; an interim JPEG placeholder; the seed is unchanged (FR-12).
  - **Tests:** `scripts/test_check_image_prompts.py`, `scripts/test_make_placeholder_images.py`.
  - **Depends on:** T-IMG-PLACEHOLDERS

- [x] **T-IMG-LOCAL — Local demo override with the legacy images** (owner request 2026-12-05, ADR-0025 addendum)
  - **Goal:** the owner can demo locally with the legacy images, which are never copied into the app or committed.
  - **Acceptance:**
    1. Profile `legacy-images` (never with `prod`) serves `/images/**` from `petstore.legacy-images-dir` first,
       then from the committed placeholders.
    2. Startup fails fast on a missing folder.
    3. `app/src/main/resources/static/images/` is unchanged.
  - **Tests:** `LegacyImagesOverrideTests`, `DefaultImagesTests`, `LegacyImagesConfigTests`.
  - **Depends on:** T-IMG-PLACEHOLDERS

- [x] **T-IMG-MAP-LOCAL — Legacy home image map with `legacy-images`** (owner request 2026-12-06, ADR-0025 addendum)
  - **Goal:** in the private local demo, `main.screen` shows the legacy `splash.gif` image map instead of the SVG.
  - **Acceptance:**
    1. With `dev,legacy-images`, `main.screen` renders `<img src=".../images/splash.gif" usemap="#petmap">` and
       `<map name="petmap">` with the six legacy areas, hrefs and coords (`P/docroot/main.jsp:44-70`), and no SVG map. `signon_welcome.screen`,
       which includes the same fragment, does the same.
    2. In every other profile `main.screen` renders the SVG map unchanged; the contract suite is untouched.
    3. One profile expression (`LegacyImagesConfig.PROFILE`) guards both the resource override and the new model advice.
    4. No legacy image is copied or committed; `app/src/main/resources/static/images/` is unchanged.
  - **Tests:** `LegacyImagesModelAdviceTests` (profile guards), `LegacyImageMapTests` (image map with
    `dev,legacy-images`), `DefaultHomeMapTests` (SVG in `test`).
  - **Depends on:** T-IMG-LOCAL, T-CATALOG

- [x] **T-IMG-CHECK — Verify the committed placeholder images** (repurposed 2026-12-05, ADR-0025 addendum: the owner
  dropped the generated replacement images)
  - **Goal:** the committed images are the labeled placeholders at every legacy path; no original artwork is
    committed.
  - **Inputs:** `docs/image-prompts.md` (paths, sizes, subjects); `app/src/main/resources/static/images/`.
  - **Acceptance:**
    1. Every path in the list and in its Additions table exists with its format (GIF; JPEG for `fish1.jpg`) and
       size, and nothing else is in the folder:
       `check_image_prompts.py --images app/src/main/resources/static/images --with-additions`.
    2. Every file carries the "Generated placeholder, not the legacy artwork" label.
    3. (Moved to T-CATALOG: the SVG home map.)
  - **Tests:** `scripts/test_committed_images.py`.
  - **Depends on:** T-IMG-PLACEHOLDERS, T-IMG-FISH1

## Contract suite (Phase 5; the human unlocks with `touch .claude/TESTS_UNLOCKED`)

All T-CT tasks follow these rules:
- Write tests only, derived from `requirements.md`, `design-spec.md` and the legacy evidence. Do not write production
  code.
- Use exactly the FRs and slice tags of the design-spec §13 FR → slice map; FR-19 covers that slice's screens in all
  three locales.
- Names and tags follow design-spec §13. Failures are injected only through the §13 failure seams. Tests read the
  hand-off by waiting for the outbox.
- The tests are expected to fail (or be pending). They compile against the contract-surface types only.

**Acceptance for each T-CT task:**
1. Every FR (or bracketed part) listed for its slice in the map has at least one test.
2. The task ends with an FR → test table, and lists any FR it could not test with the reason.

- [x] **T-CT-BASE — Contract support**
  - **Goal:** shared contract infrastructure.
  - **Inputs:** design-spec §5, §13.
  - **Acceptance:**
    1. `ContractTestBase`, `FixedTestBeans` and the Flyway-reset extension (which also clears the outbox).
    2. Helpers for `data-amount`/`data-currency`, the CSRF token and waiting for the outbox.
    3. The DTD fixtures with the Sun copyright header.
    4. The Flyway reset runs for **every** `@SpringBootTest` class on the `test` profile, not only contract classes:
       all cached test contexts share the in-memory database `jdbc:h2:mem:petstore` (T-SCAFFOLD review).
    5. Constructor injection in the support classes and tests (CLAUDE.md).
    6. First step (Phase 4 review, finding S5): a throwaway probe of how `@ParameterizedTest` and `@TestFactory`
       invocations appear in the JUnit XML with the phrased-name reporter. Then either require the `[FR-nn]…` prefix
       in their `name=` (enforced by the tag meta-test) or record the limitation in an ADR-0022 addendum, so no
       contract result drops out of the equivalence report unnoticed.
  - **Tests:** the tag meta-test passes.
  - **Depends on:** T-TOOLING, T-BUNDLES
- [x] **T-CT-SHARED** — slice `shared` in the map. **Depends on:** T-CT-BASE
- [x] **T-CT-CATALOG** — slice `catalog` in the map. **Depends on:** T-CT-BASE
- [x] **T-CT-CART** — slice `cart` in the map. **Depends on:** T-CT-BASE
- [x] **T-CT-SIGNON** — slice `signon` in the map. **Depends on:** T-CT-BASE
- [x] **T-CT-CUSTOMER** — slice `customer` in the map. **Depends on:** T-CT-BASE
- [x] **T-CT-ORDER** — slice `order` in the map, including the Playwright journeys in `contract.e2e` (browse → cart →
  sign on → checkout; sign-up; locale switch). **Depends on:** T-CT-BASE
- [x] **T-CT-APPROVE — Review and lock**
  - **Goal:** an approved, locked suite.
  - **Acceptance:**
    1. A grep over the suite shows every FR-01–75 in at least one display name, under its mapped slice tag.
    2. The reviewer subagent has no open blocker.
    3. The owner commits "test: approved contract suite" and removes the unlock.
  - **Tests:** the tag meta-test passes; `verify` green with all slices pending.
  - **Depends on:** all T-CT-*

## Slices (Phase 6; one fresh session per task)

- [x] **T-SHARED — Cross-cutting web layer**
  - **Goal:** locale, layout, errors and landing for all screens.
  - **Inputs:** design-spec §1, §2, §7, §10, §11; ADR-0003, 0015, 0017, 0018, 0027.
  - **Acceptance:**
    1. `Money`/`Currencies`; session `LocaleResolver` with the one-request override and `CurrentLocale`.
    2. `MessageSource` without the system-locale fallback.
    3. The layout fragments fed by model attributes (§1), including `signedOn`.
    4. The landing redirect and `changelocale.do` with the `ScreenPaths` allow-list.
    5. The global HTML and REST handlers (with `NoResourceFoundException`), the localized 404, `general_error` and
       correlation ID; the MDC filter; UTF-8.
    6. JaCoCo enforcement switched **on**.
    7. Tag `shared` removed.
  - **Tests:** contract slice `shared`; unit tests for `Money`, locale resolution, the allow-list, exception mapping
    order (NFR-16), the correlation filter (NFR-15), the template scan with no `th:utext` (NFR-23), and the
    configuration values (NFR-22).
  - **Demo:** only the error and landing pages work; every screen link is dead until T-CATALOG.
  - **Depends on:** T-CT-APPROVE

- [x] **T-CATALOG — Browse, search, seed**
  - **Goal:** catalog screens and API on Flyway seed data.
  - **Inputs:** design-spec §2–4, §6; `catalog.md`; `Populate-UTF8.xml` (seed port); ADR-0005, 0019, 0025.
  - **Acceptance:**
    1. `V10_0` schema and `V10_1` seed (5/16/28 + 15/48/83 detail rows).
    2. `CatalogService` with paging rules, search rules and not-in-locale → `NotFoundException`.
    3. The catalog templates and the `sidebarCategories` advice.
    4. `/api/v1` catalog endpoints.
    5. Tag `catalog` removed.
    6. `main.screen` shows the original SVG home map with five labeled regions linking to
       `category.screen?category_id=X` (ADR-0025; moved here from T-IMG-CHECK, 2026-12-05).
  - **Tests:** contract slice `catalog`; unit tests for keyword parsing (lower-case, ≤10, wildcards), the page
    parameter fallback and the item mapping (NFR-21); integration tests for the seed counts in `dev`/`test` and no
    demo data in `prod` (NFR-08), and `open-in-view=false` (NFR-09).
  - **Demo:** browse and search work. Cart, sign-in, account and checkout links are dead.
  - **Depends on:** T-SHARED, T-BUNDLES

- [x] **T-CART — Session cart**
  - **Goal:** anonymous shopping.
  - **Inputs:** design-spec §2, §3, §7, §8; `cart.md`; ADR-0011, 0017, 0020.
  - **Acceptance:**
    1. A serializable session `Cart` (insertion order) and `CartService`.
    2. POST-only actions (`params="!action"` on GET), the 999 cap, unknown item → 404.
    3. Re-pricing by locale and the missing-locale line; `CartTotals`; catalog lookup failure → error.
    4. `/api/v1/cart`.
    5. Tag `cart` removed.
  - **Tests:** contract slice `cart`; unit tests for the quantity parsing and rules, totals, the missing-locale line
    and cart serialization (NFR-20).
  - **Demo:** browse, search and cart work. Check Out, sign-in and account are dead.
  - **Depends on:** T-CATALOG

- [x] **T-SIGNON — Sign-on, sign-off, sign-up step 1**
  - **Goal:** Spring Security on the legacy URLs.
  - **Inputs:** design-spec §2, §3, §6, §9; `signon.md`; ADR-0009–0012, 0014, 0026.
  - **Acceptance:**
    1. `V30_0` schema and the `@Profile({"dev","test"})` Java seed `V30_1` (BCrypt).
    2. Form login with the forward entry point and the request cache without `continue`; protection rules.
    3. Session rotation, the `bp_signon` cookie, sign-off with the locale kept.
    4. `createuser.do` with `PendingRegistration`; the `SignedOn` event; the demo pre-fill flag; prod hardening.
    5. `/api/v1/csrf`.
    6. Tag `signon` removed.
    7. The startup log no longer shows Boot's "Using generated security password" (the `UserDetailsService` over
       `signon_user` makes Boot back off; T-SCAFFOLD review).
  - **Tests:** contract slice `signon`; unit tests for the registration rules, the cookie writer and pre-fill off by
    default (NFR-30); integration tests for the BCrypt column (NFR-10) and prod cookie flags and HSTS (NFR-14).
  - **Demo:** sign-on and sign-off work. Sign-up stops at `create_customer.screen` (dead until T-CUSTOMER); account
    and checkout are dead.
  - **Depends on:** T-CART

- [x] **T-CUSTOMER — Account and sign-up step 2**
  - **Goal:** account view and edit, atomic sign-up, encrypted card, my-list and banner.
  - **Inputs:** design-spec §1, §3, §6, §8; `customer.md`; ADR-0009, 0013, 0016.
  - **Acceptance:**
    1. `V40_0` schema and the `@Profile({"dev","test"})` Java seed `V40_1`.
    2. The AES-GCM converter with the env key and the prod fail-fast check. The key's encoding and length are decided
       here (a "never assume" stop), and the labeled demo key is added to `application-dev.yml` and
       `application-test.yml` (deferred from T-SCAFFOLD, owner decision 2026-12-05).
    3. Account screens (masked card, empty-means-keep, option lists with the stored-value rule) and Bean Validation
       re-render.
    4. `createcustomer.do` in one transaction with sign-in; the `SignedOn` locale listener; the `myList` and
       `adviceBanner` advice.
    5. `/api/v1/account`.
    6. Tag `customer` removed.
  - **Tests:** contract slice `customer`; unit tests for the converter round-trip and the fixed nonce, the
    validators and `toString` redaction (NFR-13); integration tests for the encrypted column (NFR-11) and atomic
    sign-up rollback.
  - **Demo:** everything but checkout works. Check Out leads to the order form, which is dead until T-ORDER.
  - **Depends on:** T-SIGNON

- [x] **T-ORDER — Checkout and hand-off**
  - **Goal:** checkout, IDs, event, PurchaseOrder 1.1 XML.
  - **Inputs:** design-spec §3, §5, §6; `purchaseorder.md`, `uidgen.md`, `asyncsender.md`, `xmldocuments.md`;
    ADR-0006–0008 + addendum, 0016.
  - **Acceptance:**
    1. `V50_0` (`order_id_seq`, `event_publication`).
    2. `OrderIdAllocator`, `OrderEvents`, `CheckoutService` (empty-cart check before the ID, clear after commit,
       rollback on failure).
    3. The async OPC listener writing hardened, DTD-valid XML to the outbox.
    4. The order form with validation; `/api/v1/orders`.
    5. Tag `order` removed (the E2E journeys pass with `-Pe2e`).
  - **Tests:** contract slice `order`; unit tests for the XML writer (amount format, masking, the `StreetName`
    rule), XXE rejection (NFR-19), ID formatting, and a log-capture test that no order XML or card number is logged
    (NFR-13); module test with `Scenario` (NFR-18); concurrent ID allocation test (NFR-17).
  - **Demo:** the full journey works; no dead links remain.
  - **Depends on:** T-CUSTOMER

## Harden and present (Phase 7)

- [x] **T-CI — GitHub Actions**
  - **Goal:** minimal CI (ADR-0023 + addendum).
  - **Acceptance:**
    1. One workflow on push and pull request, JDK 21: `./mvnw verify`, `./mvnw verify -Pe2e`, Gitleaks.
    2. It fails if `contract.pending` is not empty.
    3. It runs `scripts/equivalence_matrix.py` and uploads `docs/equivalence-matrix.md` as an artifact.
    4. No deployment.
    5. Gitleaks is proved once: a planted fake secret in a file outside the `.gitleaks.toml` allowlist fails the scan
       (on a throwaway branch, never merged; T-SCAFFOLD review).
  - **Tests:** a green run on the owner's push (the owner pushes).
  - **Status (2026-12-06):** done. Green run on `task/T-CI` (run 47709417814: build and gitleaks passed). Gitleaks proof on the
    throwaway branch (run 47709994916): gitleaks failed, build passed. See the plan of record.
  - **Depends on:** T-ORDER

- [x] **T-README — README**
  - **Goal:** prerequisites, build, run, test, demo walkthrough, doc links, the legacy-source note (not
    redistributed; how to place it in `legacy/`; `scripts/check-legacy.sh`), and the Boot 3.5 support note
    (OOS-16).
  - **Acceptance:** a fresh clone can follow it to a running app.
  - **Tests:** manual walkthrough recorded in the plan of record.
  - **Depends on:** T-ORDER
  - **Note (owner request 2026-12-05):** an interim `README.md` already exists. It covers the prerequisites, the
    local run, the `legacy/` setup, the `legacy-images` profile, build and test, the scripts and the doc links.
    T-README extends it (demo walkthrough, Boot 3.5 support note) rather than starting over.

- [x] **T-EVIDENCE — Reports and executive summary**
  - **Goal:** real numbers for the review.
  - **Acceptance:**
    1. `scripts/repeat-verify.sh 5` output captured in `docs/evidence/`.
    2. `docs/equivalence-matrix.md` generated.
    3. The contract-diff check since the approval commit contains only the owner-approved edits recorded in the plan of
       record (owner decision 2026-12-06; was "is empty"). Output captured in `docs/evidence/`.
    4. `docs/executive-summary.md` filled from the template with every number cited from a report.
  - **Tests:** the matrix shows no gaps and no pending slices.
  - **Depends on:** T-CI, T-README

- [x] **T-DEFAULT-PROFILE — Run as `dev` when no profile is set**
  - **Goal:** someone who starts the app with no profile gets the demo store, not a startup failure or an empty
    catalog (ADR-0028, design-spec §11).
  - **Acceptance:**
    1. The decision is recorded before the code (ADR-0028).
    2. With no profile, the app starts as `dev`: demo catalog and accounts, demo card key.
    3. With no profile, one WARN line says the app runs with demo data and that production needs `prod`; with an
       explicit profile there is no such line.
    4. `prod` is unchanged: without `PETSTORE_DB_URL` and `PETSTORE_CARD_KEY` it still fails at startup.
    5. `./mvnw verify` is green; no contract test changes.
  - **Tests:** unit tests for the warning and for the default profile in `application.yml`; a manual run with no
    profile and one with `prod`.
  - **Status (2026-12-07):** done on branch `fix/default-dev-profile`. `./mvnw clean verify`: 962 tests, 0 failures,
    coverage met. Manual runs: with no profile, the jar started as `dev` with the warning, showed the catalog and
    signed on `j2ee`; with `prod` and no environment variables it still failed at startup.
  - **Depends on:** T-README

- [x] **T-MONGO-SPIKE — Optional MongoDB catalog spike**
  - **Goal:** the catalog on MongoDB behind the same repositories, on its own branch with a `mongo` profile
    (ADR-0024, design-spec §14).
  - **Acceptance:**
    1. The order-history decision is recorded at the start (ADR-0024 addendum).
    2. The catalog contract tests pass with the `mongo` profile, with collections reset per test class.
    3. The write-up (effort, findings, recommendation) is an ADR-0024 addendum.
    4. The main branch is untouched.
  - **Tests:** contract slice `catalog` with the `mongo` profile and Testcontainers.
  - **Start decisions (2026-12-06, ADR-0024 addendum):** catalog only (no order history); branch `spike/mongodb`; no
    fixed time limit (optional extra credit); `./mvnw verify -Pmongo` with a test-scope Testcontainers customizer and a
    Flyway `afterMigrate` reload; JSON seed generated from V10_1.
  - **Status (2026-12-06):** done on `spike/mongodb`. `./mvnw clean verify -Pmongo`: 257 tests, 0 failures (83 catalog
    contract tests). Default `./mvnw clean verify`: 996 tests, green. Result in the ADR-0024 addendum; evidence in
    `docs/evidence/mongo-spike.txt`.
  - **Depends on:** T-EVIDENCE

- [x] **T-MONGO-EXT — Optional: account data and the order-ID counter on MongoDB (spike branch)**
  - **Goal:** extend the spike to `signon_user`, `customer` and `order_id_seq` on the `mongo` profile (ADR-0024
    addendum 2026-12-07, design-spec §14.1). The event registry stays on JPA/H2.
  - **Acceptance:**
    1. The decisions are recorded before the code (ADR-0024 addendum 2026-12-07).
    2. On `mongo`, users, customers and the order-ID counter are read and written in MongoDB. The card number is
       stored encrypted.
    3. Sign-up is atomic on MongoDB (FR-39): when the customer insert fails, no user is left.
    4. Order IDs keep the format and start of ADR-0006 and are not given back on rollback (NFR-17).
    5. Every slice's contract tests pass on `./mvnw verify -Pmongo`, unedited, with the new collections reset per
       test class. The two `e2e` browser journeys are not part of `-Pmongo`: they run only under `-Pe2e`
       (wording clarified after the second review, 2026-12-07).
    6. The default `./mvnw verify` is unchanged in behavior and green. `main` is untouched.
    7. The README run steps use a replica set. The result, evidence and executive summary are updated.
  - **Tests:** the contract tests of all slices on `-Pmongo`; `mongo`-tagged integration tests for each new
    MongoDB class and for sign-up atomicity; unit tests (default build) for the mapping and the transaction-manager
    alias.
  - **Status (2026-12-07):** done on `spike/mongodb`. `./mvnw clean verify -Pmongo`: 596 tests, 0 failures (the
    contract tests of all six slices, without the `e2e` browser journeys, + 19 new `mongo` tests). Default `./mvnw clean verify`: 1016 tests, green, coverage met.
    Manual run against a replica set as in the README. Result in the ADR-0024 addendum; evidence in
    `docs/evidence/mongo-spike.txt`.
  - **Depends on:** T-MONGO-SPIKE

- [x] **T-MONGO-NOH2 — Optional: an H2-free `mongo` profile (spike branch)**
  - **Goal:** on `mongo`, start no DataSource, JPA, Flyway or H2, and keep the Spring Modulith event registry in
    MongoDB (ADR-0024 addendum "H2-free `mongo` profile", design-spec §14.1).
  - **Acceptance:**
    1. The decisions are recorded before the code.
    2. On `mongo`, the context has no `DataSource` and no `EntityManagerFactory`, and the event registry stores in
       the `event_publication` collection.
    3. `mongo` has one transaction manager, a `MongoTransactionManager`; `accountTransactionManager` resolves to it.
    4. The contract tests of the six slices pass on `./mvnw verify -Pmongo`, unedited, with the locked
       `FlywayResetExtension` unchanged.
    5. A `dev,mongo` run seeds the catalog and the demo accounts, takes an order, and stores its completed
       `OrderPlaced` publication in MongoDB, with no H2 file.
    6. The default `./mvnw verify` is unchanged in behavior and green.
  - **Tests:** a `mongo`-tagged context test for 2–3; unit tests for the startup runner, the event-publication reset
    callback and the test Flyway adapter; the contract tests on `-Pmongo`. `MongoCatalogRepositoryParityTests` is
    retired (owner decision).
  - **Status (2026-12-07):** done on `spike/mongodb`. After the review fixes, `./mvnw clean verify -Pmongo`: 358
    tests, 0 failures (331 contract tests + 27 `mongo` tests), no relational log line. Default `./mvnw clean verify`: 1029 tests, green,
    coverage met. Manual `dev,mongo` run: two orders across a restart, publications completed in MongoDB, no H2
    file. Result in the ADR-0024 addendum; evidence in `docs/evidence/mongo-spike.txt`.
  - **Depends on:** T-MONGO-EXT
