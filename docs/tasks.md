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
1. Remove its tag from `contract.pending` first.
2. Run its contract tests and confirm they fail for the expected reason.
3. Then implement.

## Order at a glance
`T-SCAFFOLD` → `T-TOOLING` + `T-BUNDLES` (+ `T-IMG-PROMPTS` any time) → `T-CT-BASE` → `T-CT-*` → approval →
`T-SHARED` → `T-CATALOG` → `T-SIGNON` → `T-CUSTOMER` → `T-CART` → `T-ORDER` → `T-CI` → `T-README` →
`T-EVIDENCE` → (`T-MONGO-SPIKE`)

---

## Setup

- [ ] **T-SCAFFOLD — Buildable skeleton**
  - **Goal:** an empty Spring Boot app with modules, profiles and every quality gate, so later tasks only add code.
  - **Inputs:** design-spec §1, §11, §12, §13; ADR-0001, 0002, 0021, 0022, 0027.
  - **Acceptance:**
    1. `app/` Maven project with the wrapper, Java 21, only the dependencies of design-spec §12.
    2. Packages `shared`, `catalog`, `signon`, `customer`, `cart`, `order`, each with an `internal` package.
    3. `application.yml` with the `dev`, `test` and `prod` profiles and the keys of design-spec §11.
    4. Spotless `check` bound to `verify`; `-Xlint:all -Werror`; JaCoCo gate 80/70.
    5. `e2e` profile with Playwright.
    6. `contract.pending` = all six slice tags.
    7. The contract-surface types (design-spec §13) as signatures only. Fixed test beans and the Flyway-reset
       extension in `contract/support`; human unlock needed.
    8. ADR-0001 addendum and a plan-of-record entry with the pinned Boot, Modulith and Flyway versions.
  - **Tests:** `ModularityTests`; a context-load test per profile (`prod` with a dummy `PETSTORE_CARD_KEY`);
    `./mvnw verify` and `./mvnw verify -Pe2e` both green.
  - **Depends on:** —

- [ ] **T-TOOLING — Equivalence report and tag rules**
  - **Goal:** the report can show parity vs deviation from real results (ADR-0022 + addendum).
  - **Inputs:** `scripts/equivalence_matrix.py`; requirements header; design-spec §13.
  - **Acceptance:**
    1. The script reports parity and deviation counts.
    2. A deviation row passes only if its tests carry the row's ADR; a parity row's test may carry `[ADR-0004]`
       only.
    3. NFR rows are ignored; slices still in `contract.pending` are reported as pending.
    4. A tag meta-test (unit, outside `contract`) enforces: exactly one of parity/deviation, one slice tag, and
       deviation ⇔ `[ADR-nnnn]` in the display name.
  - **Tests:** the script runs against fixture JUnit XML in `scripts/testdata/` (pass, fail, missing-ADR cases); the
    meta-test passes on an empty contract package.
  - **Depends on:** T-SCAFFOLD

- [ ] **T-BUNDLES — Message bundles from legacy text**
  - **Goal:** one template set can render each locale's legacy text (ADR-0003, FR-19).
  - **Inputs:** `P/docroot/*.jsp`, `ja/`, `zh/`, `screendefinitions_*.xml` (read-only).
  - **Acceptance:**
    1. `messages.properties`, `messages_ja_JP.properties` and `messages_zh_CN.properties` (UTF-8) hold every visible
       string and screen title, keyed `<screen>.<element>`.
    2. Drift is kept as found (partly English ja titles).
    3. A per-locale text table in `app/src/test/resources/contract/text/` is produced for the contract tests.
    4. The new strings from design-spec §8 and §10 are in the base bundle only.
  - **Tests:** a unit test that every key in the ja and zh bundles exists in the base bundle and that no value is
    empty.
  - **Depends on:** T-SCAFFOLD

- [ ] **T-IMG-PROMPTS — Image prompt list**
  - **Goal:** prompts for new same-subject images (ADR-0025 addendum).
  - **Inputs:** image file names in `P/docroot/images` (names and GIF header sizes only); seed `image` columns.
  - **Acceptance:** `docs/image-prompts.md` lists path, pixel size, subject (from seed text or the file name) and the
    shared house style for all 42 paths; no description of the originals.
  - **Tests:** a script check that the list's paths equal the legacy file names.
  - **Depends on:** —

- [ ] **T-IMG-CHECK — Verify owner-generated images**
  - **Goal:** the images the owner generated sit at the legacy paths.
  - **Inputs:** owner-added files under `app/src/main/resources/static/images/`.
  - **Acceptance:**
    1. Every path in the list exists, is a GIF, and has the listed size.
    2. The labeling note "generated replacements" is in place.
    3. The SVG home map is in place.
  - **Tests:** a unit test that compares the files against the list.
  - **Depends on:** T-IMG-PROMPTS, owner action

## Contract suite (Phase 5; the human unlocks with `touch .claude/TESTS_UNLOCKED`)

All contract-suite tasks:
- Write tests only, derived from `requirements.md`, `design-spec.md` and the legacy evidence.
- Display names, tags and slice tags follow design-spec §13.
- The tests are expected to fail. They compile against the contract-surface types only.
- Each task ends with a table mapping FR → tests.

- [ ] **T-CT-BASE — Contract support**
  - **Goal:** shared contract infrastructure.
  - **Inputs:** design-spec §5, §13.
  - **Acceptance:**
    1. `ContractTestBase` and `FixedTestBeans`.
    2. Helpers to read `data-amount`/`data-currency`, the CSRF token and the outbox.
    3. The DTD fixtures with the Sun copyright header.
  - **Tests:** n/a (infrastructure).
  - **Depends on:** T-TOOLING, T-BUNDLES

- [ ] **T-CT-CATALOG** — FR-01–13, FR-70 (seeded startup), FR-19 for catalog screens, FR-75 catalog/search
  endpoints. Tag `catalog`. **Depends on:** T-CT-BASE
- [ ] **T-CT-SIGNON** — FR-21–24, FR-26–38, FR-19 for sign-on screens, FR-75 csrf endpoint. Tag `signon`.
  **Depends on:** T-CT-BASE
- [ ] **T-CT-ACCOUNT** — FR-13 (profile-driven), FR-18, FR-24 (`customer.*` paths), FR-25 (`update_customer.screen`),
  FR-39–48, FR-75 account endpoints. Tag `customer`. **Depends on:** T-CT-BASE
- [ ] **T-CT-CART** — FR-15, FR-34 (cart actions), FR-49–57 (cart side), FR-74, FR-75 cart endpoints. Tag `cart`.
  **Depends on:** T-CT-BASE
- [ ] **T-CT-ORDER** — FR-25 (`order.do`), FR-57 (order and XML side), FR-58–68, FR-75 orders endpoint. Tag `order`.
  **Depends on:** T-CT-BASE
- [ ] **T-CT-PLATFORM** — FR-14, FR-16, FR-17, FR-20, FR-69, FR-71–73. Tag `shared`. **Depends on:** T-CT-BASE
- [ ] **T-CT-E2E** — Playwright journeys (browse → cart → sign on → checkout; sign-up; locale switch) under
  `contract/e2e`, citing their FRs. Tag `order` (they need every slice). **Depends on:** T-CT-BASE
- [ ] **T-CT-APPROVE — Review and lock**
  - **Goal:** an approved, locked suite.
  - **Acceptance:**
    1. Every FR-01–75 has at least one test (the matrix shows no "No test" except slices in `contract.pending`).
    2. The reviewer subagent has no open blocker.
    3. The owner commits "test: approved contract suite" and removes the unlock.
  - **Tests:** the tag meta-test passes; `verify` green with all slices pending.
  - **Depends on:** all T-CT-*

## Slices (Phase 6; one fresh session per task)

- [ ] **T-SHARED — Cross-cutting web layer**
  - **Goal:** locale, layout, errors and landing for all screens.
  - **Inputs:** design-spec §1, §2, §7, §10, §11; ADR-0003, 0015, 0017, 0018, 0027.
  - **Acceptance:**
    1. `Money`/`Currencies`; session `LocaleResolver` with the one-request override and `CurrentLocale`.
    2. `MessageSource` without the system-locale fallback.
    3. The layout fragments (banner, sidebar placeholder, footer).
    4. The landing redirect and `changelocale.do` with the `ScreenPaths` allow-list.
    5. The global HTML and REST handlers; the localized 404, `general_error` and correlation ID; MDC filter; UTF-8.
    6. The tag `shared` removed from `contract.pending`.
  - **Tests:** T-CT-PLATFORM contract tests; unit tests for `Money`, locale resolution, the allow-list, exception
    mapping order (NFR-16), the correlation filter (NFR-15), and the template scan with no `th:utext` (NFR-23).
  - **Depends on:** T-CT-APPROVE

- [ ] **T-CATALOG — Browse, search, seed**
  - **Goal:** catalog screens and API on Flyway seed data.
  - **Inputs:** design-spec §2–4, §6; `catalog.md`; `Populate-UTF8.xml` (seed port); ADR-0005, 0019, 0025.
  - **Acceptance:**
    1. Catalog schema migration plus the seed SQL in `db/seed` (counts 5/16/28/83).
    2. `CatalogService` with paging rules, search rules and not-in-locale → `NotFoundException`.
    3. The catalog templates and the sidebar.
    4. `/api/v1` catalog endpoints.
    5. Tag `catalog` removed.
  - **Tests:** T-CT-CATALOG; unit tests for keyword parsing (lower-case, ≤10, wildcards), page-parameter fallback,
    and the item mapping (NFR-21); seed-count integration test (NFR-08).
  - **Depends on:** T-SHARED, T-BUNDLES

- [ ] **T-SIGNON — Sign-on, sign-off, sign-up step 1**
  - **Goal:** Spring Security on the legacy URLs.
  - **Inputs:** design-spec §2, §3, §9; `signon.md`; ADR-0009–0012, 0014, 0026.
  - **Acceptance:**
    1. `signon_user` migration and seed users (BCrypt).
    2. The filter chain, CSRF, session rotation, the `bp_signon` cookie, and sign-off with locale kept.
    3. `createuser.do` with `PendingRegistration`, and the `SignedOn` event.
    4. The demo pre-fill flag; the prod hardening.
    5. `/api/v1/csrf`.
    6. Tag `signon` removed.
  - **Tests:** T-CT-SIGNON; unit tests for the registration rules, the cookie writer and pre-fill off by default
    (NFR-30); integration tests for the BCrypt column (NFR-10) and prod cookie flags and HSTS (NFR-14).
  - **Depends on:** T-SHARED

- [ ] **T-CUSTOMER — Account and sign-up step 2**
  - **Goal:** account view and edit, atomic sign-up, encrypted card.
  - **Inputs:** design-spec §3, §6, §8; `customer.md`; ADR-0009, 0013, 0016.
  - **Acceptance:**
    1. `customer` migration and the `V1000__DemoAccounts` Java migration.
    2. The AES-GCM converter with the env key and the prod fail-fast check.
    3. Account screens (masked card, empty-means-keep, option lists with the stored-value rule), and Bean
       Validation re-render.
    4. `createcustomer.do` in one transaction with sign-in; the `SignedOn` locale listener; my-list/banner data.
    5. `/api/v1/account`.
    6. Tag `customer` removed.
  - **Tests:** T-CT-ACCOUNT; unit tests for the converter round-trip and the fixed nonce, the validators,
    `toString` redaction (NFR-13); integration tests for the encrypted column (NFR-11) and atomic sign-up rollback.
  - **Depends on:** T-SIGNON

- [ ] **T-CART — Session cart**
  - **Goal:** cart rules and display.
  - **Inputs:** design-spec §3, §7, §8; `cart.md`; ADR-0011, 0017, 0020.
  - **Acceptance:**
    1. A serializable session `Cart` (insertion order) and `CartService`.
    2. POST-only actions, the 999 cap, unknown item → 404.
    3. Re-pricing by locale and the missing-locale line; `CartTotals`; catalog lookup failure → error.
    4. `/api/v1/cart`.
    5. Tag `cart` removed.
  - **Tests:** T-CT-CART; unit tests for the quantity parsing and rules, totals, the missing-locale line and cart
    serialization (NFR-20).
  - **Depends on:** T-CATALOG

- [ ] **T-ORDER — Checkout and hand-off**
  - **Goal:** checkout, IDs, event, PurchaseOrder 1.1 XML.
  - **Inputs:** design-spec §3, §5, §6; `purchaseorder.md`, `uidgen.md`, `asyncsender.md`, `xmldocuments.md`;
    ADR-0006–0008, 0016.
  - **Acceptance:**
    1. `order_id_seq` migration; the Modulith JPA registry.
    2. `CheckoutService` (empty-cart check before the ID, clear after commit, failure rollback).
    3. `OrderPlaced`; the OPC listener writing hardened, DTD-valid XML to the outbox.
    4. The order form with validation; `/api/v1/orders`.
    5. Tag `order` removed (the E2E journeys pass with `-Pe2e`).
  - **Tests:** T-CT-ORDER and T-CT-E2E; unit tests for the XML writer (amount format, masking, `StreetName`
    rule), the XXE rejection (NFR-19) and the ID formatting; module test with `Scenario` (NFR-18); concurrent ID
    allocation test (NFR-17).
  - **Depends on:** T-CART, T-CUSTOMER

## Harden and present (Phase 7)

- [ ] **T-CI — GitHub Actions**
  - **Goal:** minimal CI (ADR-0023).
  - **Acceptance:**
    1. One workflow on push and pull request, JDK 21: `./mvnw verify`, `./mvnw verify -Pe2e`, Gitleaks.
    2. It fails if `contract.pending` is not empty.
    3. It runs `scripts/equivalence_matrix.py` after the tests and uploads `docs/equivalence-matrix.md` as an
       artifact.
    4. No deployment.
  - **Tests:** a green run on the owner's push (the owner pushes).
  - **Depends on:** T-ORDER

- [ ] **T-README — README**
  - **Goal:** prerequisites, build, run, test, demo walkthrough, doc links, and the legacy-source note (not
    redistributed; how to place it in `legacy/`; `scripts/check-legacy.sh`).
  - **Acceptance:** a fresh clone can follow it to a running app.
  - **Tests:** manual walkthrough recorded in the plan of record.
  - **Depends on:** T-ORDER

- [ ] **T-EVIDENCE — Reports and executive summary**
  - **Goal:** real numbers for the review.
  - **Acceptance:**
    1. `scripts/repeat-verify.sh 5` output captured.
    2. `docs/equivalence-matrix.md` generated.
    3. The contract-diff check since the approval commit is empty.
    4. `docs/executive-summary.md` filled from the template with every number cited from a report.
  - **Tests:** the matrix shows no gaps and `contract.pending` is empty.
  - **Depends on:** T-CI, T-README

- [ ] **T-MONGO-SPIKE — Optional MongoDB catalog spike**
  - **Goal:** the catalog on MongoDB behind the same repositories, on its own branch (ADR-0024, design-spec §14).
  - **Acceptance:**
    1. The order-history decision is recorded at the start (ADR-0024 addendum).
    2. The catalog contract tests pass on the spike profile.
    3. The write-up (effort, findings, recommendation) is an ADR-0024 addendum.
    4. The main branch is untouched.
  - **Tests:** T-CT-CATALOG against the spike profile with Testcontainers.
  - **Depends on:** T-EVIDENCE
