# Plan of Record

Append-only log of what changed in the migration, when, and why. Newest entries go at the bottom.
Do not edit or delete past entries; correct them with a new entry.

---

## 2026-12-04 — Phase 1: discovery of the legacy petstore app

**What changed**
- Confirmed the legacy version is **Java Pet Store 1.3.1_02** (`legacy/petstore1.3.1_02/docs/README:2`,
  `docs/release_notes.txt:5`, J2EE 1.3 DTDs in `src/apps/petstore/src/application.xml`).
- Confirmed that petstore sends orders to OPC by **JMS only**. `OrderEJBAction` calls `AsyncSender`, which sends the
  PurchaseOrder 1.1 XML as a `TextMessage` to `jms/opc/OrderQueue`. The `webservices/` variant does not change this:
  its JAX-RPC services are OPC↔supplier and admin only.
- Wrote the discovery docs from 15 read-only subagent reports (11 inventory, 4 audit). I wrote all the files myself.
- Corrected the legacy-side facts in `docs/technology-guide.md` that were marked _(confirm in discovery)_:
  - The platform is J2SE 1.4.1.
  - Database: Cloudscape, with its datasource.
  - Seed data: loaded by `PopulateServlet`, not by Ant SQL scripts.
  - Session bean names are now listed.
  - The PO/LineItem CMP beans are deployed by OPC, not petstore.
  - Petstore has no inventory or order tables.
  - Passwords are stored in plaintext.
  - i18n: three locales, no resource bundles.
  - Money is double/float.
  - uidgen details are recorded.
  - JMS details are recorded.
  - JavaMail is OPC-side.

  No status (Decided/Proposed/Optional/Out of scope) was changed, and no modern-side choice was changed.

**Files touched**
- Added under `docs/discovery/`:
  - `inventory.md` and `audit.md`.
  - Component docs: `catalog.md`, `customer.md`, `signon.md`, `cart.md`, `purchaseorder.md`, `uidgen.md`,
    `asyncsender.md`, `servicelocator.md`, `xmldocuments.md`, `waf.md`, `petstore-webapp.md`.
- Modified: `docs/technology-guide.md`.
- Added: `docs/plan-of-record.md` (this file).
- `legacy/` is unchanged (`git status` shows no changes under it).

**Evidence**
- `audit.md` has AUD-1 to AUD-77, numbered in order. Every row cites at least one `file:line`.
- About 40 citations were checked by opening the cited lines. Two subagent citations were wrong and were corrected
  before writing (`application.xml` module lines; the catalog page-cache key, `CacheTag.java:71-73`).
- No credential values appear in the docs. Credential locations are cited, and the values are left out.
- The legacy app was **not run**. Every finding comes from reading the source.
- There is no code, so there are no tests to report.

**Decisions / ADRs**
- None. The audit dispositions are **proposed only**, for the Phase 2 interview. The 24 open questions are listed in
  `docs/discovery/inventory.md`.

---

## 2026-12-05 — Phase 2: interview decisions

**What changed**
- Ran the Phase 2 interview: one topic at a time, recommendation first. Topics: UI, module boundaries, persistence
  and database, the petstore→OPC hand-off, sign-on security, coding standard, test strategy, CI/CD scope, the MongoDB
  stretch goal, placeholder images, all 24 open questions (`docs/discovery/inventory.md` §7), each High finding
  individually, Medium findings by theme, and Low findings in one batch.
- Recorded the answers as ADR-0001 to ADR-0025 in `docs/adr/`. `docs/adr/README.md` maps every finding (AUD-1 to
  AUD-77) and every open question (OQ1 to OQ24) to exactly one ADR.
- `docs/discovery/audit.md`: every disposition is now decided and cites its ADR. The column is renamed from
  "Proposed disposition" to "Disposition", and deviations are marked *(deviation)*. Findings, evidence and risk are
  unchanged.
- `docs/technology-guide.md`: replacement-map statuses changed from Proposed to Decided with ADR links. Corrected
  these entries:
  - HTTP API (now `/api/v1`, a deviation);
  - message format (XML kept at the OPC edge);
  - i18n (all three locales);
  - CI (minimal + Gitleaks; CodeQL, Dependabot and SonarCloud are follow-ups);
  - testing (Playwright `e2e` profile);
  - MongoDB (branch spike, catalog + order history, no inventory);
  - Spring Boot profiles.

  Added rows for card encryption, placeholder images and catalog caching.

**Key decisions** (details in the ADRs)
- Thymeleaf keeps the legacy `*.screen`/`*.do` URLs, with one template set plus message bundles (0003). A thin REST
  API under `/api/v1` (0004).
- Modules: `catalog`, `customer`, `signon`, `cart`, `order`, `shared`; controllers live inside the modules (0002).
- H2, Spring Data JPA, Flyway, with seed data in dev/test only (0005). Order ID = sequence, keeping `"1001"+n` (0006).
- Modulith `OrderPlaced` event + JPA publication registry. A stub OPC adapter emits DTD-valid PurchaseOrder 1.1 XML.
  Orders are not persisted (0007). The dummy card is kept with its fields un-swapped and its number masked (0008).
- Spring Security on the legacy sign-on URLs. Two-screen sign-up saved atomically. Protected pages are the legacy 4
  plus `order.do` and `update_customer.screen`. CSRF, with state-changing links moved to POST. BCrypt (0009–0012).
- Card number: AES-GCM at rest, masked on screen (0013).
- Money: `BigDecimal` at the currency scale, `HALF_EVEN` (0017).
- Test strategy (0022): contract tests tagged `@Tag("parity")` or `@Tag("deviation")`, and deviations carry the ADR in
  the display name (`[FR-05][ADR-0010] …`).

**Conflicts found and resolved in the interview**
- The MongoDB "add order history" answer conflicted with AUD-32 (orders not persisted). Resolved: order history is
  spike-only. The main app still does not persist orders (ADR-0024).
- The owner's AUD-19 note "Passwords must be encrypted and not plain text" was clarified to mean the card number in
  the hand-off. It is now masked to the last 4 digits (ADR-0008). User passwords are covered by ADR-0012.

**Still open**
- What happens to a cart line whose item is missing in the new locale (EST-15 when switching to ja_JP). This was not
  asked in the interview and is recorded as open in ADR-0020. It must be decided before the cart task.

**Exceptions to CLAUDE.md defaults, made explicit in ADRs**
- AES-GCM nonces are random (ADR-0013). Correlation IDs are random UUIDs from an injectable supplier (ADR-0015).
  Neither is a business ID or affects observable behavior; tests assert on decrypted or fixed values.

**Follow-ups (out of scope)**
- TLS at the proxy (AUD-23), lockout and rate limiting (AUD-15), OPC/supplier/admin-only classes (AUD-71), catalog
  caching if ever needed (AUD-58), CodeQL, Dependabot, SonarCloud, card-key rotation.

**Files touched**
- Added: `docs/adr/README.md`, `docs/adr/0001-*.md` … `docs/adr/0025-*.md`.
- Modified: `docs/discovery/audit.md`, `docs/technology-guide.md`, `docs/plan-of-record.md` (this entry).
- Unchanged: `legacy/`, `docs/discovery/inventory.md` and the component docs, `CLAUDE.md`. No code.
- To check a citation, the file names in `legacy/…/docroot/images` were listed (42 GIFs, for ADR-0025). No image
  contents were opened.

**Evidence**
- See the verification output in this session: 77 audit rows, none left "Proposed"; every AUD and OQ ID resolves to
  an existing ADR; `scripts/check-legacy.sh`: "legacy/ unchanged (747 files match the baseline)".

**Next**
- `requirements.md` and `design-spec.md` pick these decisions up in their own phase. Each deviation's requirement row
  uses `Contract (deviation: ADR-nnnn)`. `scripts/equivalence_matrix.py` needs to read the parity/deviation tags
  (ADR-0022).

---

## 2026-12-05 — Phase 2: owner review of the ADRs

**What changed**
- **ADR-0020 (addendum):** decided the open item. A cart line whose item is missing in the new locale (EST-15 in ja_JP)
  shows en_US text with no price. It cannot be purchased, and it is excluded from the total and the order. If no
  purchasable line remains, checkout behaves as an empty cart. The owner chose this from three options; the other two
  mixed currencies. ADR-0018 now points to it. ADR-0018's not-found rule for ja item pages and lists is unchanged.
- **ADR-0013, ADR-0015, ADR-0022:** the AES-GCM nonce source and the correlation-ID supplier are injectable. Contract
  and integration tests replace both with fixed-value test beans. Random values are used in production only.
- **ADR-0024:** whether the MongoDB spike includes order history is **deferred** to the start of the spike. This
  supersedes the "spike covers catalog + orders" line in the previous entry. The main app does not persist orders
  (AUD-32) either way.
- `docs/adr/README.md`, `audit.md` notes and `technology-guide.md` were updated to match.

**Not changed: placeholder images (ADR-0025)**
- The owner asked to copy the original legacy images into `app/` and commit them. This is on hold.
  `legacy/petstore1.3.1_02/IMAGE_COPYRIGHT` says the graphics "may not be reproduced in any form, in whole or in part,
  by any means without prior written authorization of Sun and its licensors". ADR-0025 stays as written until the
  owner decides.

**Files touched**
- `docs/adr/0013-*.md`, `0015-*.md`, `0018-*.md`, `0020-*.md`, `0022-*.md`, `0024-*.md`, `README.md`;
  `docs/discovery/audit.md`; `docs/technology-guide.md`; this file. `legacy/` was read only: the license files were
  opened to check the image terms.

---

## 2026-12-05 — Phase 2: image decision (ADR-0025 amended)

**What changed**
- This resolves the image item left on hold in the previous entry. After seeing the `IMAGE_COPYRIGHT` terms, the owner
  asked for AI-generated images "very close to the originals". Claude declined that framing: a close imitation would
  still reproduce the artwork in part. Claude offered new images of the **same subjects** instead.
- Decision (ADR-0025 addendum): new GIFs at the same paths and pixel sizes. Each one shows the subject named by the
  seed data or file name. The originals are never used as a reference (no image-to-image, no tracing, no describing
  their composition). Claude writes the prompt list; the owner generates the images with their own tool, confirms its
  terms allow committing the output, and adds the files.
- Updated: `docs/adr/0025-placeholder-images.md` (addendum), `docs/adr/README.md`, `docs/technology-guide.md`.

**Next**
- The prompt list becomes its own task when `tasks.md` is written.

---

## 2026-12-05 — Phase 3: approach, requirements, design spec, tasks

**What changed**
- Wrote `approach.md`, `requirements.md` (FR-01–FR-75, NFR-01–NFR-30, OOS-1–OOS-15, and a generated AUD coverage
  table), `design-spec.md` (module map, URL catalog, Mermaid flows, `/api/v1` contract, event catalog, data model,
  MongoDB mapping, design choices DC-1–DC-28) and `tasks.md` (T-SCAFFOLD through T-EVIDENCE, optional
  T-MONGO-SPIKE).
- Updated `technology-guide.md`:
  - fixed the status legend;
  - seed data comes from `Populate-UTF8.xml`, not SQL scripts;
  - cart state is a session-scoped bean;
  - every status links its ADR;
  - Playwright Decided, PIT Optional;
  - added rows/notes for the context root, demo pre-fill, the Modulith registry, JAXP, Jackson and currency display.

**Decisions taken in this phase** (owner answers in the planning session)
- **FR vs NFR** (ADR-0022 addendum): fixes a test can observe are FR deviation rows. Invisible fixes are NFRs with a
  named proof, kept out of the equivalence matrix.
- **Pending slices** (ADR-0022 addendum): a slice tag per contract class and a `contract.pending` excludedGroups
  list. This resolves the conflict between "write the whole locked suite first" (PLAYBOOK) and "every task ends
  green" (CLAUDE.md).
- **ADR-0026:** the demo-credential pre-fill happens only with `petstore.demo-prefill` (dev/test).
- **ADR-0027:** context path `/petstore`; `/` and `/index.jsp` redirect to `main.screen`.
- **ADR-0017 addendum:** currency is asserted by amount and currency code via `data-amount`/`data-currency`. The
  JDK 1.4 symbols cannot be confirmed from source.
- **ADR-0012 addendum:** every registration rule failure re-renders the form. Legacy showed `duplicate_account`.
- **ADR-0018 addendum:** an unknown category, product or item ID returns the localized 404.
- **ADR-0016 addendum:** card options are Java(TM) Card, Duke Express, Meow Card; months 01–12; years 2001–2005;
  plus the stored-value rule (seed `VISA`, `04/04`).

**Legacy files opened** (citation checks only, read-only)
- `P/docroot/create_customer.jsp` and `edit_customer.jsp` option lists.
- Seed `CardType`/`ExpiryDate` lines in `Populate-UTF8.xml`; no credential values were copied.
- `fmt:setLocale`/`fmt:formatNumber` lines in the en/ja/zh JSPs.
- `LICENSE` §1b: sample code may be redistributed; graphical images are excluded. The copied DTDs keep their header.

**Files touched**
- Added: `docs/approach.md`, `docs/requirements.md`, `docs/design-spec.md`, `docs/tasks.md`,
  `docs/adr/0026-demo-credential-prefill.md`, `docs/adr/0027-context-root-and-landing.md`.
- Modified: `docs/technology-guide.md`; addenda in `docs/adr/0012-*`, `0016-*`, `0017-*`, `0018-*`, `0022-*`;
  `docs/adr/README.md`; this file.
- Unchanged: `legacy/`, `docs/discovery/**`, `CLAUDE.md`, `scripts/`. No code.

**Evidence**
- `scripts/equivalence_matrix.py` parses all 75 FR rows (0/75 passing, as expected with no tests).
- The AUD coverage table maps every AUD-1–AUD-77 to at least one FR, NFR or OOS row.
- Every deviation row names an existing ADR file.

**Flagged for owner review** (design values that no ADR fixes exactly)
- Card-number format "12–19 digits, spaces or dashes allowed" (ADR-0016 said "sensible length").
- REST status codes (409 for an empty cart or duplicate, 400 with a `fields` map) and the `/api/v1/csrf` endpoint.
- The fixed test clock `2026-01-15T10:00Z`.
- Flattening the six customer CMP tables into one `customer` table (DC-9).

---

## 2026-12-05 — Phase 3: design review findings applied

**Input:** an external architecture review of the Phase 3 docs (`phase3-design-review.md`, outside this repo, 22
findings). The cited legacy lines were checked before acting:
- `SignOnFilter.java:145` forwards, it does not redirect;
- `product.jsp:66-72,130-146` pages with `start`/`count`;
- the seed has 15/48/83 detail rows.

All 22 findings were accepted. None were rejected.

**Owner decisions** (interview)
- FR-24: keep the legacy **forward** (parity). Design §3/§9 corrected: `setUseForward(true)`.
- The OPC listener stays **asynchronous in every profile**; tests wait for it (Scenario/Awaitility). FR-66 is
  reworded to failures inside the checkout transaction (ADR-0007 addendum).
- Slice order: **cart moves right after catalog**. New order: shared → catalog → cart → signon → customer → order.
- **Spring Boot 3.5.x pinned** instead of Boot 4.x (ADR-0001 addendum). The owner confirmed this after being told
  that Boot 3.5 is, to Claude's knowledge, past its open-source support end. The upgrade is follow-up OOS-16.

**Applied without a question** (each follows from the docs, the ADRs or the review's evidence)
- Tests are tagged with the latest slice they need. One FR → slice map in design-spec §13 drives the T-CT tasks
  (1, 14). `contract.pending` only shrinks. E2E runs by package plus profile (10). REST names on a deviation FR carry
  two ADRs, and the script reads pending slices from the map (9) (ADR-0022 addendum).
- Failure seams named: `UserRegistration`, `OrderIdAllocator`, `OrderEvents`, `CatalogService` (4).
- Full contract-surface signatures, with `OrderContact` instead of the clashing `ContactInfo` and `lineNumber` as a
  String (5).
- `NoResourceFoundException` handles unknown paths (6). The request cache no longer adds `?continue` (7).
- Seed ownership per module, per-module Flyway version ranges, and the Java seed migrations behind
  `@Profile({"dev","test"})` (8).
- Layout data comes from module-owned `@ModelAttribute` advice, plus a `customer → catalog` edge (11).
- Contract support is written only in T-CT-BASE. JaCoCo enforcement is off in the scaffold and switched on in
  T-SHARED (12). Each slice lists its known dead links (13).
- `create_customer.screen` with no pending registration goes to sign-on. CSRF 403 comes before 404, and GET
  `cart.do?action` returns 405 (15).
- CI runs the equivalence report and the pending gate (ADR-0023 addendum) (16). Notes on which ADR the tests cite
  (ADR-0017 and ADR-0020 addenda) (17).
- Seed counts corrected (18). The missing NFR proofs are added to their tasks (19). FR-04 paging (20). Mongo spike
  clarifications (21). REST `Error.fields`, the `Account` body, the Gitleaks allowlist, prod test env vars, and the
  dependencies not used (22).

**Files touched**
- `docs/requirements.md` (FR-04, FR-24, FR-66, NFR-01, NFR-18, OOS-16)
- `docs/design-spec.md` (§1–6, §9–15)
- `docs/tasks.md` (rewritten for the new order and map)
- `docs/approach.md`
- `docs/technology-guide.md`
- ADR addenda: `0001`, `0007`, `0017`, `0020`, `0022`, `0023`; `docs/adr/README.md`
- This file

`legacy/` was read only.

---

## 2026-12-05 — T-SCAFFOLD: buildable skeleton

**What changed**
- New Maven project `app/` with the wrapper (Maven 3.10.2). Versions pinned: **Spring Boot 3.5.16, Spring Modulith
  1.4.14, Flyway 11.7.2** (Boot-managed). Flyway needs **no separate H2 module**: `flyway-core` 11.7.2 migrates H2
  (seen in the context-load tests). Full version list: ADR-0001 addendum "versions pinned at scaffold".
- Only the design-spec §12 dependencies. `spring-boot-maven-plugin` is declared too, because CLAUDE.md's run command
  (`./mvnw spring-boot:run`) needs it.
- Modules `shared`, `catalog`, `cart`, `signon`, `customer`, `order`, each with an `internal` package. The non-shared
  modules declare `allowedDependencies` from the design-spec §1 graph, so `ModularityTests` enforces the map.
- `application.yml` plus `application-dev.yml`, `-test.yml`, `-prod.yml` with the §11 keys. The prod profile also
  sets the §9 values `server.servlet.session.cookie.secure=true` and `server.forward-headers-strategy=framework`.
- `.gitleaks.toml` (default rules + allowlist for `application-dev.yml`, `application-test.yml`,
  `db/seed/demo-accounts.yml`). `.gitignore` gains `app/data/` (the disposable dev H2 file database, §6).
- `signon.internal.SecurityConfig`: the single `SecurityFilterChain`, permit-all, CSRF on (session repository,
  `X-CSRF-TOKEN` header).
- Quality gates: Spotless `check` bound to `verify` (google-java-format); `-Xlint:all -Werror`; JaCoCo with the
  80/70 rule and `jacoco.haltOnFailure=false` (T-SHARED sets it to `true`).
- Annotation processing is off (`<proc>none</proc>`). `spring-modulith-starter-core` brings two annotation
  processors (`spring-modulith-apt`, `spring-boot-configuration-processor`) whose output is not used (§12 excludes
  `spring-modulith-docs`), and their presence raises a `processing` lint warning that `-Werror` turns into an error.
  Turning processing off keeps `-Xlint:all -Werror` as written; no lint category is suppressed.
- Surefire and Failsafe exclude `${contract.pending}` = `shared,catalog,cart,signon,customer,order` and the package
  `contract/e2e`. The `e2e` profile adds Playwright and makes Failsafe run only `**/contract/e2e/**`.
- `junit-platform.properties`: random method order (ADR-0022).
- The design-spec §13 contract-surface types, as signatures. `Money.of/plus/times` throw
  `UnsupportedOperationException` until T-SHARED. The redacted `toString` of `OrderContact`, `OrderPlaced` and
  `PlacedOrderDocument` is left to T-ORDER (noted in their Javadoc).
- Nothing under `contract/`.

**Owner decision (never-assume stop)**
- No doc said how the AES-GCM card key is encoded or how long it is, and the dev/test profiles needed a "labeled demo
  key". Options offered: Base64 256-bit, Base64 128-bit, or defer. **Owner chose: defer to T-CUSTOMER.** The scaffold
  has only `petstore.card-key: ${PETSTORE_CARD_KEY}`. T-CUSTOMER decides the encoding and adds the demo key with the
  converter. Updated: `tasks.md` (T-SCAFFOLD AC3 note, T-CUSTOMER AC2) and `design-spec.md` §11. This is a sequencing
  decision, not a design decision, so it has no ADR.

**Known, left to later tasks**
- Spring Boot logs "Using generated security password" at startup, because no `UserDetailsService` exists yet. No
  login mechanism is configured, so that password can't be used. T-SIGNON's `UserDetailsService` makes Boot back off.
- The prod fail-fast on a missing `PETSTORE_CARD_KEY` comes with its consumer in T-CUSTOMER (AC2). Nothing reads the
  key yet.

**Files touched**
- `app/pom.xml`, `app/mvnw`, `app/mvnw.cmd`, `app/.mvn/wrapper/maven-wrapper.properties`
- `app/src/main/java/com/example/petstore/**` (application class, 12 `package-info.java`, 18 contract-surface
  types, `signon/internal/SecurityConfig.java`)
- `app/src/main/resources/application{,-dev,-test,-prod}.yml`
- `app/src/test/java/com/example/petstore/{ModularityTests,DevProfileContextTests,TestProfileContextTests,ProdProfileContextTests}.java`,
  `.../signon/internal/SecurityConfigTests.java`, `app/src/test/resources/junit-platform.properties`
- `.gitleaks.toml`, `.gitignore`, `docs/tasks.md`, `docs/design-spec.md`, ADR-0001 addendum, this file

**Test evidence**
- TDD red first: config tests failed on missing values (for example `expected: "/petstore" but was: null`), the
  security tests got 401 from Boot's default chain, and the module test lacked the six modules.
- `./mvnw verify` (JDK 21.0.13): BUILD SUCCESS, 12 tests, 0 failures. `./mvnw verify -Pe2e`: BUILD SUCCESS, Failsafe
  "No tests to run". Both also BUILD SUCCESS on JDK 25.0.3.
- Gate probes (throwaway, deleted): a test tagged `catalog` was skipped, and it ran with `-Dcontract.pending=none`;
  a misformatted file failed `verify` at `spotless:check`.
- Gitleaks is not installed locally; `.gitleaks.toml` is first exercised in CI (T-CI).

`legacy/` was read only.

---

## 2026-12-05 — T-SCAFFOLD: review findings applied

**Input:** the reviewer subagent's report on T-SCAFFOLD: APPROVE WITH CHANGES, no blockers, 4 should-fix, 6 nits.
The work is on branch `task/T-SCAFFOLD`. The earlier entry's "on main" assumption came from a stale session snapshot.

**Correction to the T-SCAFFOLD entry above:** it said `ModularityTests` "enforces the map". It did not enforce the
`shared` edge: `shared` had no `@ApplicationModule`, and the annotation's default (`OPEN_TOKEN`) allows every module.
Now fixed (below).

**Owner decisions**
- **Constructor injection in tests too.** CLAUDE.md updated (Engineering rules), plus an ADR-0022 addendum.
- The owner approved Claude's recommendations for the other findings:
  - accept `spring-modulith-docs` as an unused transitive test dependency (design-spec §12, technology guide);
  - an ADR-0021 addendum for `<proc>none</proc>`;
  - a fixed random-order seed (ADR-0022 addendum);
  - notes on later tasks.

**Changes**
1. `shared/package-info.java`: `@ApplicationModule(allowedDependencies = {})`, so `shared` may depend on no module
   (design-spec §1).
2. `SecurityConfigTests`:
   - `csrfTokenIsAcceptedFromTheHeader` (it used `csrf().asHeader()`, which takes any header name) is replaced by
     `sessionTokenIsAcceptedFromTheXCsrfTokenHeader`. It reads the real session token, asserts the header name
     `X-CSRF-TOKEN`, and posts it in that literal header.
   - New: `csrfTokenIsNotIssuedAsACookie`.
3. `ModularityTests`: new `eachModuleDeclaresExactlyItsDesignDependencies`. It checks each module's declared
   `allowedDependencies` against the §1 graph, with an empty list for `shared`.
4. Constructor injection in `DevProfileContextTests`, `TestProfileContextTests`, `ProdProfileContextTests`,
   `SecurityConfigTests`. `junit-platform.properties` gains `spring.test.constructor.autowire.mode=all` and the seed
   `junit.jupiter.execution.order.random.seed=20260115`.
5. Docs:
   - design-spec §12 note on `spring-modulith-docs`;
   - technology guide (Spring Modulith entry);
   - ADR-0021 and ADR-0022 addenda;
   - CLAUDE.md;
   - `tasks.md` notes: T-CT-BASE AC4 (Flyway reset for every test-profile `@SpringBootTest` class; shared in-memory
     database) and AC5 (constructor injection); T-SIGNON AC7 (no generated-password log); T-CI AC5 (planted-secret
     Gitleaks check).

**Test evidence**
- TDD red: `eachModuleDeclaresExactlyItsDesignDependencies` failed ("Expecting actual not to be null", the missing
  annotation on `shared`) before change 1, and passed after it.
- Mutation check (throwaway, reverted): with `CookieCsrfTokenRepository` swapped in, both new CSRF tests failed.
  With the real config they pass.
- `./mvnw verify` (JDK 21.0.13): BUILD SUCCESS, 14 tests, 0 failures. `./mvnw verify -Pe2e`: BUILD SUCCESS, Failsafe
  "No tests to run".

---

## 2026-12-05 — T-TOOLING: equivalence report and tag rules

**Branch:** `task/T-TOOLING-BUNDLES` (the owner's branch, on top of e3ca1d0).

**Owner decisions** (this session; recorded in an ADR-0022 addendum)
1. **Display names in the JUnit XML.** Surefire wrote method names, not display names. For example, the
   `SecurityConfigTests` XML had `name="csrfTokenIsNotIssuedAsACookie"`. Surefire and Failsafe now use the built-in
   `JUnit5Xml30StatelessReporter` with `usePhrasedTestCaseMethodName=true`. No new dependency.
2. **Partly pending FRs** are judged on the tests that ran, with a "pending: …" note. If no test ran, the FR is a
   gap. An FR is "Pending" only when all its slices are pending.

**Changes**
1. `app/pom.xml`: the reporter configuration in Surefire and Failsafe. `contract.pending` is unchanged.
2. `scripts/equivalence_matrix.py`, rewritten:
   - The row kind (parity or deviation plus its ADR) comes from the verification level.
   - The FR and ADRs come from the leading display-name prefix only.
   - The ADR prefix rule (AC2), with "Fail (ADR prefix)" when it is broken.
   - Pending comes from `contract.pending` in `app/pom.xml` and the design-spec §13 map: en-dash ranges are
     expanded, bracketed parts dropped, and "E2E journeys" is ignored.
   - Summary: parity and deviation rows passing, and the Pending count.
   - NFR rows are never read.
3. `scripts/test_equivalence_matrix.py` (stdlib `unittest`, 21 tests) with fixture roots:
   `scripts/testdata/{pass,fail,missing_adr,pending,pending_gap}/`. `.gitignore` re-includes
   `scripts/testdata/*/app/target/`.
4. Test sources, `com.example.petstore.testsupport`:
   - `ContractTagRules`: the rules.
   - `ContractTagRulesTests`: 11 tests over `fixtures/ContractTagFixtures`. The fixtures use `@FixtureCase`, which
     is `@Testable` only, so Jupiter never runs them.
   - `ContractTagMetaTests`: scans `com.example.petstore.contract`.
5. Docs:
   - an ADR-0022 addendum;
   - design-spec §13 (meta-test classes, XML display names, report outcomes);
   - the technology guide (a Surefire/Failsafe entry, and the `equivalence_matrix.py` row);
   - `tasks.md` (T-TOOLING ticked).

**Test evidence**
- Probe (throwaway, deleted): `@DisplayName("[FR-99][ADR-0004] probe")`.
  - Surefire XML before the change: `name="probe"`.
  - After the change: `name="[FR-99][ADR-0004] probe"` in Surefire, and the same in Failsafe (as `ReporterProbeIT`).
- TDD red:
  - The Python suite had 8 failures and 9 errors against the old script.
  - The Java tests did not compile without `ContractTagRules`.
- Green:
  - `python3 -m unittest discover -s scripts`: 21 tests OK.
  - `./mvnw -q verify`: exit 0.
  - `./mvnw verify -Pe2e`: BUILD SUCCESS, Surefire 26 tests, 0 failures (14 before plus 12 new).
- On the real reports, `python3 scripts/equivalence_matrix.py` gives: parity 0 / 37, deviation 0 / 38, Pending 75,
  no gaps, exit 0.

**Notes for later tasks**
- The meta-test checks only the tag and name rules (AC5). It does not check that a test's slice tag matches the
  §13 map, or that its ADR matches the requirement row (the script checks the ADR).
- `contract.e2e` classes import Playwright, which is only on the `e2e` profile's classpath. Test compilation in
  the default build would then fail. T-CT-BASE or T-CT-ORDER must settle this before the first journey is written.
  That is a "never assume" stop for that task.

---

## 2026-12-05 — T-BUNDLES: message bundles from legacy text

**Branch:** `task/T-TOOLING-BUNDLES`.

**Owner decisions** (this session; recorded in addenda to ADR-0003 and ADR-0016)
1. **Empty = absent.** The ja/zh copies differ from English in structure. Some elements exist in one locale only:
   - ja/zh `signon_failed.jsp` has a back link and a second message line;
   - `mylist.jsp` has a subtitle;
   - `signoff.jsp` has different lines;
   - the account forms have 月/年 labels;
   - `order_completed.jsp` and `search.jsp` have text after the dynamic value.

   Each element has one key, and an empty value marks a locale that does not have it. The allowed empties
   (24) are listed with evidence in `i18n/empty-keys.tsv`. This refines the T-BUNDLES AC "no value is empty";
   tasks.md is annotated.
2. **English field order** in one template set. Labels are bound to their fields.
3. **TSV text tables** (`key`, `text`, `source`), generated from the legacy files, not from the bundles.
4. **The §8 option lists apply in every locale.** The ja/zh state lists and the other ja/zh option values are
   dropped. State labels fall back to English. Country, language and category labels are translated where legacy
   has them.

**Changes**
1. `scripts/extract_bundles.py`: the generator, read-only on `legacy/`.
   - It extracts the visible text nodes of each JSP: text, `alt`, button values, value-only `<waf:option/>` labels.
   - It aligns them to keys through `scripts/bundles/map.txt` and fails on any count or text mismatch.
   - The output is idempotent: two runs give identical files.
2. Generated files:
   - `app/src/main/resources/messages.properties`: 245 legacy keys plus 27 new keys;
   - `messages_ja_JP.properties`: 230 entries;
   - `messages_zh_CN.properties`: 228 entries;
   - `app/src/test/resources/contract/text/{en_US,ja_JP,zh_CN}.tsv`: 232, 231 and 228 rows;
   - `app/src/test/resources/i18n/empty-keys.tsv`.
3. New strings, base only (AC4):
   - the design-spec §8 validation keys (now listed in §8);
   - `not_found.title`, `not_found.message`, `general_error.correlation_id` (§10).

   Their English wording is new and is open to owner review.
4. `MessageBundlesTests` (unit, `com.example.petstore.shared`) checks that:
   - every ja/zh key is in the base bundle;
   - the empty values are exactly the allowed ones;
   - the files are strict UTF-8 with no duplicate keys;
   - the new strings are in the base bundle only;
   - every screen has a title.
5. Docs:
   - addenda to ADR-0003 and ADR-0016;
   - design-spec §7 (bundle rules, the empty-message rendering rule), §8 (validation keys), §13 (text-table
     format);
   - the technology guide (a generator row);
   - `tasks.md` (T-BUNDLES ticked, with the AC note).

**Left out, with reasons**
- `signon_create`: its JSP `create_user.jsp` does not exist, and it has no URL.
- `index.jsp` and `populating.jsp`: replaced by the redirect and the seed (FR-70, FR-71).
- The `template.jsp` CSS.
- The `<head>` title inside `general_error.jsp`: not visible, and it echoed the exception message.
- Punctuation residue (`|`, `/`, `@`) and the hidden `itemQuantity_` name.

**Test evidence**
- TDD red: `MessageBundlesTests` failed 5 of 5 (no bundle resources) before the generator ran.
- Green:
  - `./mvnw -q verify`: exit 0.
  - `./mvnw verify -Pe2e`: BUILD SUCCESS, Surefire 31 tests, 0 failures (26 before plus 5 new).
  - `python3 -m unittest discover -s scripts`: OK.
  - `scripts/check-legacy.sh`: `legacy/` unchanged (747 files match the baseline).

**Notes for later tasks**
- T-SHARED: configure the `MessageSource` as in design-spec §7.
- Templates: render an element only when its message is non-empty.
- FR-33 ("You are signed out."): ja/zh legacy `signoff.jsp` has no such line (`signoff.heading` is empty there).
  T-CT-SIGNON should assert that text in en_US only, or by the text table.

---

## 2026-12-05 — T-IMG-PROMPTS: image prompt list (waiting on owner subjects)

**Branch:** `task/T-IMG` (from `main`).

**Owner decisions** (this session; recorded in an ADR-0025 addendum)
1. **House style:** flat vector illustration (wording in `docs/image-prompts.md`).
2. **Subjects for 14 paths:**
   - 13 paths have no seed or code reference: `bird2/3/5/6`, `cat2/4`, `dog3`, `frog1`, `jrat1`, `lizard1`,
     `logo-topbar`, `search`, `separator`.
   - `dog5.gif` is shared by the Dalmatian and the Labrador Retriever in the seed.
   - The owner asked to have Claude identify `jrat1.gif` from the image. Claude pointed out that ADR-0025 says image
     contents are never opened.
   - Instead, the owner will look at those images and write the subject's name only, in the "Subjects to confirm"
     table. Claude did not open any image.

**Changes**
1. `docs/image-prompts.md`:
   - the house style and production notes;
   - the prompt list for all 42 paths (path, size from the GIF header, subject, subject source, prompt);
   - the "Subjects to confirm" table, 14 rows with a blank owner column; their prompts are marked provisional;
   - the open point about `fish1.jpg`.
2. `scripts/check_image_prompts.py`, with `scripts/test_check_image_prompts.py` (8 tests; fixtures are header-only
   GIFs built in a temp directory).
3. Docs: an ADR-0025 addendum, and a technology-guide row.

**Facts found** (file names, GIF headers and the seed only)
- Sizes:
  - pets 120x90;
  - category icons 74x74 to 83x81;
  - category banners 298x60;
  - `banner_logo` 377x72;
  - `logo-topbar` 287x59;
  - flags 22x15;
  - `search` 42x18;
  - `separator` 1x18;
  - `splash` 357x347.
- The seed names `lizard3.gif` for the Rattlesnake product (the subject comes from the seed, not the file name).
- `fish3.gif` is used by product Koi and by items EST-1 and EST-2 of the Angelfish product.
- The seed names `fish1.jpg` for the Angelfish product. No such file exists among the 42 (open point, owner).

**Test evidence**
- TDD red: `test_check_image_prompts` failed with an import error before the script existed.
- Green: 8 tests OK.
- `python3 scripts/check_image_prompts.py`: "42 paths match the legacy file names and GIF header sizes", exit 0.

**Status:** T-IMG-PROMPTS is not ticked yet. Once the owner fills the 14 subjects, Claude finalizes those prompts,
re-runs the check and ticks the task.

---

## 2026-12-05 — T-IMG-PROMPTS: owner subjects applied, task done

**Input:** the owner edited the prompt table in `docs/image-prompts.md` directly. Claude checked the edits and
interviewed the owner on each issue.

**Owner decisions**
1. **`bird1.gif` stays "Finch".**
   - The edit had changed it to a parakeet, with the source cell "seed: … "Parakeet"".
   - But `Populate-UTF8.xml:533-536` names product AV-SB-02 "Finch", and there is no Parakeet in the seed.
2. **`lizard3.gif` stays "Rattlesnake".**
   - The edit had changed it to a gecko.
   - But `Populate-UTF8.xml:448-451` uses it for product RP-SN-01 "Rattlesnake".
3. **`dog5.gif` is a Labrador Retriever**, knowing that the Dalmation product (K9-DL-01) shares the image. The
   source cell now names both products.
4. **Colors dropped.** bird3 and bird5 are "parrot", cat4 is "cat", frog1 is "tree frog", lizard1 is "lizard".
   This keeps ADR-0025's rule that the list records the subject name only, with nothing of the original's look.
5. **The remaining subjects:**
   - `logo-topbar.gif`: wordmark, confirmed;
   - `separator.gif`: hand-drawn gray line, confirmed;
   - `search.gif`: changed to a magnifying-glass icon with no text.

**Changes**
1. `docs/image-prompts.md`:
   - the 16 affected rows rewritten in the common prompt form;
   - subject source `owner` for owner-supplied names;
   - the "Subjects to confirm" table renamed "Owner-supplied subjects" and filled;
   - no prompt is provisional now.
2. `tasks.md`: T-IMG-PROMPTS ticked.

No ADR change is needed: these decisions follow ADR-0025 and its addenda.

**Test evidence**
- `python3 scripts/check_image_prompts.py`: "42 paths match the legacy file names and GIF header sizes", exit 0.

**Next:** the owner generates the images (owner action), then T-IMG-CHECK. The `fish1.jpg` scope question is still
open.

---

## 2026-12-05 — T-IMG-PLACEHOLDERS: interim placeholder images

**Input:** an owner request: a script (Python + Pillow, or ask) that writes a GIF at every legacy image path and size
from the list. Each GIF is a flat tile in a per-category color with the subject name, labeled as a generated
placeholder, made with no use of the original images.

**Owner decisions** (this session; recorded in an ADR-0025 addendum)
1. **Pillow:** not installed and no pip, so Claude asked. The owner installed Pillow 13.0.0 in a local `.venv/`.
   `.venv/` is added to `.gitignore`.
2. **Interim role:** the placeholders fill the 42 paths until the owner's AI images replace them file by file. The
   AI-image step stays.
3. **Tile text:** the Subject column of `docs/image-prompts.md` (seed, code and owner subjects in one place), not the
   raw file name.

**Changes**
1. `scripts/make_placeholder_images.py`:
   - It reads only the `docs/image-prompts.md` prompt list and never opens `legacy/`.
   - It writes each GIF at the listed size to `app/src/main/resources/static/images/`:
     - a flat tile in a category color, chosen by file name (birds, cats, dogs, fish, reptiles; gray otherwise);
     - a 1-pixel darker border;
     - the Subject text and "placeholder" where they fit;
     - the GIF comment "Generated placeholder, not the legacy artwork (ADR-0025). Subject: …".
   - It never overwrites a file without that comment (an owner image).
   - Its output is deterministic.
2. `scripts/test_make_placeholder_images.py`, 6 tests:
   - all 42 paths at their sizes;
   - the label comment;
   - the category colors;
   - an owner image is kept;
   - identical bytes on a rerun;
   - the category mapping.
3. `app/src/main/resources/static/images/`: 42 generated GIFs, 172 KB.
4. Docs:
   - an ADR-0025 addendum (interim placeholders);
   - a technology-guide row (the script; Pillow as a script-only tool);
   - `tasks.md`: new T-IMG-PLACEHOLDERS, ticked;
   - T-IMG-CHECK AC1 now also requires that no placeholder remains.

**Test evidence**
- TDD red: before Pillow was installed, the new test module failed on `import PIL`. That was the only error.
- Green:
  - `.venv/bin/python3 -m unittest discover -s scripts`: 14 tests OK.
  - The script output: "42 placeholders written …; 0 owner images kept".
  - `check_image_prompts.py --images app/src/main/resources/static/images`: "42 paths match …".
- A contact sheet of sample tiles was viewed. The text is legible on the pet, icon, banner, logo and map tiles. The
  flags (22x15), `search.gif` (42x18) and `separator.gif` (1x18) are too small for text and are plain tiles; their
  GIF comment still labels them.
- `./mvnw -q verify`: exit 0.
- `scripts/check-legacy.sh`: `legacy/` unchanged.

**Notes**
- Run the scripts with `.venv/bin/python3` (Pillow lives there).
- `main.screen` still gets its SVG map in the catalog slice (ADR-0025). `splash.gif` is a placeholder only for path
  parity.

---

## 2026-12-05 — T-IMG-FISH1: Angelfish image at `images/fish1.jpg`

**Input:** the owner asked about the open `fish1.jpg` point.
- The seed names `fish1.jpg` as the Angelfish product's image (`Populate-UTF8.xml:281,286,291`).
- No such file exists among the 42 legacy images.
- On re-checking, Claude found that its earlier wording ("the legacy page shows a broken image") was wrong. Only
  `item.jsp:65` renders an image, the item's, and the Angelfish items use `fish3.gif`.
- The new JSON API exposes product images, so a client could request the missing path.

**Owner decisions**
1. **Add a new image at `images/fish1.jpg`** (option 2 of 3; recorded in an ADR-0025 addendum, which also corrects
   the wording). The seed is unchanged.
2. **Claude may change the earlier tasks' unit tests** (asked first, per CLAUDE.md): the 42-file counts become
   42 + 1, and new tests are added. No existing assertion was loosened.

**Changes**
1. `docs/image-prompts.md`:
   - a new "Additions (not legacy files)" table with the Angelfish row (JPEG, 120x90, seed subject, prompt);
   - the open point replaced by a corrected note.
2. `scripts/check_image_prompts.py`:
   - It reads the additions table and a JPEG's size from its SOF segment (header only).
   - Default mode (the legacy folder): additions must be absent.
   - `--with-additions` (the app folder): additions must be present at their size.
   - A path in both tables is an error.
3. `scripts/make_placeholder_images.py`: reads both tables and writes a JPEG placeholder (with the same comment
   label) for a `.jpg` path.
4. Tests:
   - `test_check_image_prompts.py`: new `Additions` tests (5) and a JPEG-size test.
   - `test_make_placeholder_images.py`:
     - counts 42 → 43 (the owner image test: 41 → 42);
     - the size check covers both tables;
     - a new JPEG placeholder test.
5. `app/src/main/resources/static/images/fish1.jpg`: the interim placeholder.
6. Docs:
   - an ADR-0025 addendum;
   - the technology guide (the check-script row);
   - `tasks.md`: new T-IMG-FISH1, ticked; T-IMG-CHECK AC1 now covers the additions and the `--with-additions`
     command.

**Test evidence**
- TDD red: 4 failures and 5 errors (the missing functions and the missing doc table).
- One new test had a wrong expected string ("header says" instead of "JPEG header says"). It was a test written in
  this task, and it was fixed to the script's actual wording, which matches the existing GIF message.
- Green: 21 tests OK.
- The generator wrote 43 files. The 42 existing GIFs are byte-identical to before (`diff -r`); only `fish1.jpg`
  is new.
- `check_image_prompts.py` (legacy folder): "42 paths match …", exit 0.
- `check_image_prompts.py --images app/… --with-additions`: "42 paths match …; 1 addition matches", exit 0.

---

## 2026-12-05 — Merge `task/T-IMG` into `task/T-TOOLING-BUNDLES`

**Input:** an owner request.
- An uncommitted `.gitignore` change on `task/T-TOOLING-BUNDLES` blocked the merge. It added 1,252 lines, each a
  single file under `.venv/`.
- At the owner's choice it was discarded. The single `.venv/` rule from `task/T-IMG` covers those files.

**Conflicts, all resolved by keeping both sides:**
- `.gitignore`: the testdata re-include and `.venv/`;
- `docs/technology-guide.md`: the tooling rows, keeping the updated `equivalence_matrix.py` row;
- `docs/plan-of-record.md`: the T-TOOLING/T-BUNDLES entries, then the T-IMG entries.

`docs/tasks.md` merged cleanly. T-TOOLING, T-BUNDLES, T-IMG-PROMPTS, T-IMG-PLACEHOLDERS and T-IMG-FISH1 are ticked.

**Evidence after the merge**
- `./mvnw -q verify` and `./mvnw verify -Pe2e`: green, Surefire 31 tests, 0 failures.
- `.venv/bin/python3 -m unittest discover -s scripts`: OK.
- `check_image_prompts.py --with-additions` on the app images: 42 paths plus 1 addition match.
- `extract_bundles.py` regenerates identical bundles.
- `scripts/check-legacy.sh`: `legacy/` unchanged.

---

## 2026-12-05 — T-IMG-LOCAL: local demo override with the legacy images

**Branch:** `task/T-IMG-LOCAL` (from `task/T-TOOLING-BUNDLES`).

**Input:** the owner asked to git-ignore `app/src/main/resources/static/images/` and copy the original images there
for demos. Claude advised against it, for three reasons:
- The placeholders are tracked, so `.gitignore` would not stop the originals from being committed and pushed.
- `IMAGE_COPYRIGHT` restricts reproducing the graphics.
- T-IMG-CHECK would wrongly pass on the originals.

Claude offered a demo with the placeholders (A) or a local-only override (B). The owner chose B; it is recorded in
an ADR-0025 addendum.

**Changes**
1. `shared.internal.LegacyImagesConfig`:
   - It is active only under `@Profile("legacy-images & !prod")`.
   - It serves `/images/**` from `petstore.legacy-images-dir`, then from `classpath:/static/images/`.
   - It fails fast if the folder is missing, and logs a WARN.
2. `application-legacy-images.yml`: the folder key, with the default `${PETSTORE_LEGACY_IMAGES_DIR:../legacy/…/images}`,
   and a labeled "LOCAL DEMO ONLY" header.
3. Tests (`shared.internal`):
   - `LegacyImagesOverrideTests` (2): an image in the local folder is served; a missing one falls back to the
     placeholder.
   - `DefaultImagesTests` (1): without the profile, the placeholder is served.
   - `LegacyImagesConfigTests` (3): active only with the profile, never with `prod`, and fails fast on a missing
     folder.
   - The fixture `src/test/resources/legacy-images-fixture/bird1.gif` is a generated 2x2 GIF.
4. Docs:
   - an ADR-0025 addendum;
   - design-spec §11 (the profile and the key);
   - `tasks.md`: T-IMG-LOCAL added and ticked.

`app/src/main/resources/static/images/` is unchanged.

**Test evidence**
- TDD red: the new tests did not compile without `LegacyImagesConfig`.
- Green: the 6 new tests pass.
- Mutation check (throwaway, reverted): with the profile reduced to `@Profile("legacy-images")`, `isNeverActiveInProd`
  failed. It passes with the real guard.
- End-to-end run: the jar with `dev,legacy-images` on port 18080 and an in-memory H2.
  - `bird1.gif` and `splash.gif` returned 200, with byte counts equal to the legacy file sizes (5295 B and
    36097 B; the placeholders are 1515 B and 3972 B).
  - `fish1.jpg` returned 200 with the placeholder (3923 B).
  - Only sizes were compared. The legacy images were not opened.
- `./mvnw -q verify` and `./mvnw verify -Pe2e`: green, Surefire 37 tests, 0 failures (31 before plus 6 new).

**How to demo:** `cd app && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,legacy-images`. Images then come
from your local `legacy/` folder. The demo screens will exist once T-SHARED and T-CATALOG are done.

---

## 2026-12-05 — Interim README (ahead of T-README)

**Branch:** `task/T-IMG-LOCAL`.

**Input:** the owner asked for a `README.md` that covers:
- how to start the app locally;
- the role of `legacy/` (the unzipped `petstore1.3.1_02` download);
- how to enable the original images.

T-README is scheduled after T-ORDER, so this is an interim README that T-README extends (`tasks.md` note).

**Facts checked for the README**
- `legacy/` is not needed to build, test or run the app; no test reads it. It is needed for:
  - the `legacy-images` profile;
  - `scripts/check-legacy.sh`;
  - `scripts/extract_bundles.py`;
  - `scripts/check_image_prompts.py` in its default mode.
- `legacy/` holds `petstore1.3.1_02/` as unzipped. `.gitignore` lists the 747 legacy files one by one; there is no
  folder rule.

**Changes:** `README.md` (new) and the `tasks.md` T-README note.

**Walkthrough evidence**
- `cd app && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,legacy-images
  -Dspring-boot.run.arguments=--server.port=18081` started with the WARN line naming the legacy folder, and
  "Tomcat started on port 18081 … context path '/petstore'".
- `/petstore/images/bird1.gif` returned 200 with 5295 B (the legacy file's size).
- `/petstore/images/fish1.jpg` returned 200 with 3923 B (the placeholder).
- `/petstore/` returned 404 (no screens before T-SHARED and T-CATALOG; the README says so).
- The dev H2 files were created in `app/data/`, which is git-ignored.
- The jar run with `--spring.profiles.active=dev,legacy-images` was checked earlier in T-IMG-LOCAL.

---

## 2026-12-05 — `.gitignore`: one `legacy/` rule

**Input:** an owner request, following the interim README entry above.
- `.gitignore` listed the 747 legacy files one by one, with no rule for the folder.
- So any extra file in `legacy/` (a second download, a stray build output) could have been committed by accident.

**Changes**
- `.gitignore`: the 747 per-file `legacy/…` lines are replaced by one commented `legacy/` rule (763 → 18 lines).
- `README.md`: the sentence about how `legacy/` is ignored.
- The earlier entry's remark "no folder rule" no longer holds.

**Evidence**
- `git ls-files legacy`: 0 tracked files before and after.
- `git check-ignore` on every file under `legacy/`: all are ignored.
- `git status --ignored` outside `legacy/`: unchanged apart from `.gitignore` itself.
- `scripts/check-legacy.sh` reads files from disk, not Git, so it is unaffected.

---

## 2026-12-05 — Generated replacement images dropped; T-IMG-CHECK repurposed and done

**Input:** the owner no longer wants to generate new images ("that will take too long"). The app relies on the
placeholders, or on the original images when run locally.

**Owner decisions** (recorded in an ADR-0025 addendum)
1. **T-IMG-CHECK is repurposed and closed.** It now verifies the committed placeholders. The SVG home map moves to
   T-CATALOG acceptance item 6. This was chosen over retiring the task without a check.
2. **`docs/image-prompts.md` is kept, marked "not scheduled".** It still drives the placeholder generator and the
   check. This was chosen over removing the prompts.

**Changes**
1. `scripts/test_committed_images.py` (new, 2 tests): every listed path is in the app's images folder at its format
   and size, nothing extra (42 + 1 addition), and every one of the 43 files carries the placeholder label.
2. `docs/tasks.md`:
   - T-IMG-CHECK rewritten and ticked;
   - T-CATALOG gains AC6, the SVG home map.
3. `docs/adr/0025-placeholder-images.md`: a new addendum (it supersedes the AI-image addendum and the "interim"
   wording).
4. `docs/technology-guide.md`: the Images row.
5. `docs/image-prompts.md`: a status note.
6. `scripts/make_placeholder_images.py`: the docstring wording only; no code change.
7. `README.md`:
   - the private-use line now points to the placeholders;
   - the description of `image-prompts.md` in the documentation table.

**Test evidence**
- The new test passed on first run against the committed folder. TDD red is not meaningful here, because the
  checked files already existed.
- Mutation check (throwaway, reverted): with `dog1.gif` swapped for an unlabeled GIF, the test failed with
  `[] != ['dog1.gif']`. After the original was restored, `git status` showed no change.
- Full script suite (`.venv/bin/python3 -m unittest discover -s scripts`): Ran 44 tests, OK.
- `./mvnw -q verify`: exit 0.

---

## 2026-12-05 — Phase 4 review findings applied

**Branch:** `task/phase-4-review-fixes` (from `main` at `phase-4-setup`, 2353651).

**Input:** the reviewer subagent's report on the Phase 4 merge (`cf10ae4..2353651`).
- Verdict: APPROVE WITH CHANGES.
- Findings: no blockers, 5 should-fix (S1–S5), 4 nits (N1–N4), 3 questions for the owner.
- The review ran after the merge (the owner forgot it before), so the fixes go in a follow-up PR.

**Owner decisions**
- **Scope:** fix S1–S4 and N1–N4 now. S5 becomes the first step of T-CT-BASE (tasks.md item 6).
- **Q1:** keep the legacy `general_error.message` wording (ADR-0003 addendum).
- **Q2:** `legacy-images` works only together with `dev`; `!prod` is kept (ADR-0025 addendum).
- **Q3:** keep the legacy Sun footer text and links, and record why (ADR-0003 addendum).

**Changes**

| Finding | Change |
|---|---|
| S1 | `extract_bundles.py` gains `--check` (writes nothing; exit 1 if out of date). A write that would change a file under `contract/` is refused unless `.claude/TESTS_UNLOCKED` exists, and then nothing is written. Code: `apply_outputs`, `render_outputs`. New `scripts/test_extract_bundles.py` (5 tests). |
| S2 | `equivalence_matrix.py`: only test cases whose classname starts with `com.example.petstore.contract.` count. A contract test naming an FR that is not in `requirements.md` fails the report ("Unknown FR IDs", exit 1). New fixtures `scripts/testdata/{non_contract,unknown_fr}/` and 2 tests. |
| S3 | Technology guide, `make_placeholder_images.py` row: final placeholders, 42 GIFs plus `fish1.jpg`. |
| S4 | design-spec §13 and every script docstring: run the scripts' tests with `.venv/bin/python3 -m unittest discover -s scripts -v` (the image tests need Pillow; README). No test is skipped. |
| N1 | `equivalence_matrix.py` takes `--generated-at` or `SOURCE_DATE_EPOCH` for the timestamp (2 tests). |
| N2 | `LegacyImagesConfigTests` and `LegacyImagesOverrideTests` find the fixture folder on the classpath, not by a path relative to `app/`. |
| N3 | Technology guide: the reviewer row now says Sonnet. This entry records owner commit e3ca1d0 ("docs: align playbook with tasks.md (Phases 4-7)"), which updated `PLAYBOOK.md` and changed `.claude/agents/reviewer.md` from `model: opus` to `model: sonnet`. That commit came in with the Phase 4 merge, without an entry. |
| N4 | The `empty-keys.tsv` evidence for a base-empty key now names the locales that fall back to it (the two `order_complete.*_after` rows). This is the only generated file that changed. |
| Q2 | `LegacyImagesConfig` is `@Profile("legacy-images & dev & !prod")`. `LegacyImagesConfigTests` is rewritten (5 tests: active with dev; inactive without the profile, without dev, and with prod). `LegacyImagesOverrideTests` now runs `dev,legacy-images` with an in-memory database. README, design-spec §11 and `application-legacy-images.yml` are updated. |

Changing the T-IMG-LOCAL tests was part of the owner's Q2 and N2 decisions.

**Test evidence**
- TDD red, then green:
  - S2/N1: 3 failures and 1 error, then 25 tests OK.
  - S1: 5 errors, then 5 tests OK.
  - Q2: `isNotActiveWithoutDev` failed, then 8 image tests OK.
- Mutation check (throwaway, reverted): with `!prod` removed from the guard, `isNeverActiveInProd` failed.
- `extract_bundles.py --check` before regenerating:
  - Only `empty-keys.tsv` differed, so the committed bundles and contract tables are byte-identical to the script
    output. This answers the review's "unverified".
  - The regeneration ran with the tests locked; the tables were unchanged, so the guard allowed it.
- Final:
  - `.venv/bin/python3 -m unittest discover -s scripts`: 53 tests OK.
  - `./mvnw -q verify` and `./mvnw verify -Pe2e`: green, Surefire 39 tests, 0 failures (37 before; the
    `LegacyImagesConfigTests` cases went from 3 to 5).
  - `check_image_prompts.py --with-additions`: 42 + 1 match.
  - `scripts/check-legacy.sh`: unchanged.

## 2026-12-05 — T-CT-BASE: contract support

**What changed**
- S5 probe first (tasks.md item 6). A throwaway class (deleted) showed that with the phrased-name reporter each
  parameterized or dynamic invocation's XML name starts with the method's `@DisplayName`, except inside a nested
  `DynamicContainer`, where the container's name leads. Recorded in an ADR-0022 addendum. `ContractTagRules` gained
  rule `FLAT_FACTORY` (a contract factory returns only `DynamicTest`s); no `name=` rule is needed.
- `contract/support/` (test sources):
  - `ContractTestBase`: `@SpringBootTest`, `@AutoConfigureMockMvc`, the `test` profile, `@Import(FixedTestBeans)`,
    MockMvc taken through the constructor, and `get`/`post` builders that add the `/petstore` context path.
  - `FixedTestBeans`: `@Primary` `Clock` fixed at 2026-01-15T10:00:00Z UTC, a `NonceSource` returning bytes 0, 1, 2, …,
    and a `CorrelationIdSupplier` returning `test-correlation-id`. The bean names differ from production's, so no
    overriding is needed.
  - `FlywayResetExtension`: Flyway clean + migrate, then the outbox is cleared, before every top-level
    `@SpringBootTest` class on the `test` profile (criterion 4). It fails fast if a test-profile context has no
    Flyway bean. It is registered globally by JUnit autodetection, limited to this one class
    (`junit-platform.properties`, `META-INF/services/org.junit.jupiter.api.extension.Extension`).
  - `Prices`/`Price` (`data-amount`/`data-currency`), `Csrf` (hidden `_csrf` input, `X-CSRF-TOKEN`), `OutboxAwait`
    (Awaitility: `documents`, `staysEmpty`), and the package-private `HtmlTags`. Only the JDK is used; no new
    dependency.
- `contract/dtd/`: the five PurchaseOrder 1.1 DTDs (PurchaseOrder, ContactInfo, Address, CreditCard, LineItem), byte
  copies (`cmp`-checked) of `legacy/petstore1.3.1_02/src/components/*/src/com/sun/j2ee/blueprints/*/rsrc/schemas/`,
  with their Sun copyright header. The `main/resources/dtd/` copy for the adapter self-check is left to T-ORDER (production code).
- No contract test was written: T-CT-BASE maps to no FR (design-spec §13 map).
- design-spec §13 notes the as-built support and the factory rule. No technology-guide change: Awaitility and JUnit
  autodetection come with the allowed test dependencies.

**Files:** `app/src/test/java/com/example/petstore/contract/support/*` (8 files);
`app/src/test/resources/contract/dtd/*.dtd` (5); `app/src/test/resources/META-INF/services/org.junit.jupiter.api.extension.Extension`;
`app/src/test/resources/junit-platform.properties`; `testsupport/ContractTagRules.java`; new unit tests in
`testsupport/`: `FlywayResetExtensionTests` (7), `ContractTestBaseTests` (7), `HtmlHelpersTests` (8),
`OutboxAwaitTests` (6), `DtdFixturesTests` (5), `ContractFactoryRuleTests` (3) with `fixtures/FactoryFixtures`;
`docs/adr/0022-test-strategy.md`, `docs/design-spec.md`, `docs/tasks.md`.

The support unit tests live in `testsupport`, not next to the code: any `@Test` under `contract` must carry contract
tags (meta-test). No T-TOOLING test was edited; the factory-rule tests are a new class.

**Test evidence**
- Red: `test-compile` failed on the missing `contract.support` package and `ContractTagRules.FLAT_FACTORY`.
- Green: the `testsupport` tests ran 48 tests OK.
- `./mvnw verify` with `contract.pending=shared,catalog,cart,signon,customer,order`: BUILD SUCCESS, Surefire 75 tests,
  0 failures and 0 errors (39 before). Spotless check passed. The log shows the reset before `ContractTestBaseTests`,
  `TestProfileContextTests` and `DefaultImagesTests`, and none for the dev, prod and legacy-images contexts.
- `./mvnw verify -Pe2e` was not run in this task.

## 2026-12-05 — T-CT-SHARED: owner decisions before writing the tests

**Gaps found** (prime directive):
- FR-16: design-spec §3 said "the `Referer` path", but legacy returned the user to the same page with its
  parameters (`ClientStateTag.java:123-160`, `ClientStateFlowHandler.java:70-101`; AUD-12 Preserve).
- FR-73: the `not_found` texts are new and exist only in the base bundle (OOS-12), so nothing in legacy shows what a
  "localized" 404 page looks like.

**Owner decisions**
- FR-16: the redirect keeps the `Referer` query string. Recorded in an ADR-0018 addendum and in design-spec §3.
- FR-73: the 404 page counts as localized because it renders the standard layout in the current locale. Its legacy
  banner text comes from `contract/text/*.tsv`. The `not_found` message itself is not asserted. Recorded in
  design-spec §10.

## 2026-12-05 — T-CT-SHARED: contract tests for slice `shared`

**What changed:** four classes in `app/src/test/java/com/example/petstore/contract/shared/`. Each is tagged `shared` +
`deviation`, extends `ContractTestBase` and drives the app black-box through MockMvc. They import no production class.
- `LocaleReturnContractTest` (FR-16, ADR-0018): 8 tests. The redirect returns to a known screen and keeps its query
  (owner decision above). It goes to `main.screen` when there is no Referer, or the Referer is an unknown screen, an
  action, another context or another site. Legacy client-state fields are ignored.
- `Utf8ResponseContractTest` (FR-20, ADR-0018): the 404 page in en_US/ja_JP/zh_CN declares `text/html;charset=UTF-8`,
  and its bytes decode as UTF-8 to the locale's legacy banner text.
- `LandingContractTest` (FR-71, ADR-0027): `/petstore/` and `/petstore/index.jsp` → 302 to `/petstore/main.screen`.
- `NotFoundContractTest` (FR-73, ADR-0015): an unknown `*.screen` or `*.do` gives 404 with the locale's legacy banner
  text, in all three locales. The marker name is never echoed, and the check requires the real page body.
- Expected texts come from `contract/text/*.tsv` (generated from the legacy JSPs), cited per row with the JSP line.
- Not tested in this slice: the `referring_screen` parameter (its format is not specified; the banner link relies on
  the Referer), UTF-8 request decoding (no shared endpoint echoes input), a POST to an unknown `*.do` (needs a CSRF
  token from a signed-on page; covered with FR-26/FR-75 in `signon`), and UTF-8 on other slices' screens (FR-19 per
  slice).

**Test evidence**
- Diagnostic run with `-Dcontract.pending=catalog,cart,signon,customer,order` (pom unchanged): 21 tests, 21 failures,
  all because nothing is implemented yet (status 404 instead of 302, and no banner text on the bare 404). A first run
  had `neverEchoesTheRequestedName` passing on an empty body, so it now also requires the real 404 page.
- JUnit XML names start with `[FR-nn][ADR-nnnn]` for all 21 cases, parameterized ones included.
- `./mvnw clean verify` with all six slices pending: BUILD SUCCESS, Surefire 75 tests, 0 failures. The meta-test checked
  the new classes, and no contract test ran.
- `equivalence_matrix.py` (output to a scratch file): Pending 75, no gaps; FR-16, 20, 71 and 73 are Pending.

## 2026-12-05 — T-CT-CATALOG: contract tests for slice `catalog`

**Owner decision:** the page helpers shared by all slices go in `contract/support/` (a T-CT-BASE addendum):
`LegacyText` and `Pages`, with `testsupport/PageHelpersTests` (6 tests). Recorded in design-spec §13. The
tests were written before the helpers, but no red run was recorded: the first run was green.

**What changed:** `app/src/test/java/com/example/petstore/contract/catalog/`, all tagged `catalog`, black-box
through MockMvc. The only production import is the contract-surface `CatalogService` (the FR-72 failure seam,
type-level `@MockitoSpyBean`, injected through the constructor).
- `CatalogContract` (abstract): `sessionIn(locale)` via `changelocale.do`, `page(...)`, item and product link
  IDs, and prices compared by value.
- parity: `BrowseContractTest` (FR-01–05, FR-12), `SearchContractTest` (FR-06), `LocaleContractTest` (FR-10, 14,
  17), `CatalogTextContractTest` (FR-19 catalog screens × 3 locales, all table rows except `banner.sign_out`),
  `EscapingContractTest` (FR-69).
- deviation: `SearchRulesContractTest` (FR-07, 08, 09; ADR-0019), `NotInLocaleContractTest` (FR-11; ADR-0018),
  `NoPopulateContractTest` (FR-70; ADR-0005), `GeneralErrorContractTest` (FR-72; ADR-0015),
  `CatalogApiContractTest` (FR-75 catalog and search; ADR-0004).
- Expected values come from `Populate-UTF8.xml` (line cited per value), the legacy JSPs, Page.java and
  `CatalogDAOSQL.xml`. Search sets were derived by applying the legacy SEARCH_ITEMS SQL to the seed with a
  throwaway script outside the repo, not with the app.

**Not testable or left open**
- FR-09 cap at 50: the longest seed list has 28 rows, so the cap cannot be observed. Only "count > 50 is
  served" is tested.
- FR-02 ordering in ja_JP/zh_CN: the legacy collation of `order by name` is not confirmed, so order is asserted
  in en_US only; ja shows the names.
- Product item order and search order: legacy has no ORDER BY, so they are compared as sets.
- FR-05 attributes: legacy item.jsp shows `attr1` only, so only the first attribute is asserted.

**Test evidence**
- Red, with `-Dcontract.pending=shared,cart,signon,customer,order` on the command line (pom unchanged):
  71 tests, 68 failures and 2 errors. The causes: 404 instead of 200/302 (no controllers), the context fails
  to load for the seam spy (no `CatalogService` bean), and an empty JSON body. `/Populate` passed against an
  empty app, so it now also requires the localized 404 page and fails.
- `./mvnw clean verify` with all six slices pending: BUILD SUCCESS, Surefire 81 tests, 0 failures. The meta-test
  checked the new classes.

## 2026-12-05 — T-CT-CART: contract tests for slice `cart`

**What changed:** `app/src/test/java/com/example/petstore/contract/cart/`, all tagged `cart`. Forms are posted
with the CSRF token read from the pages (REST: `GET /api/v1/csrf`). The only production import is the
contract-surface `CatalogService` (the FR-74 seam).
- `CartContract` (abstract): locale switch, CSRF, `cart.do` POSTs, and reading `cart.screen` (line order,
  `itemQuantity_<id>` values, prices).
- parity: `CartContractTest` (FR-15, 49, 50, 51), `CartTextContractTest` (FR-19 cart screen × 3 locales, empty
  and with a line).
- deviation: `CartRulesContractTest` (FR-53–56; ADR-0020), `CartTotalContractTest` (FR-57 cart total; ADR-0017,
  exact `data-amount` at the currency scale), `CartPostOnlyContractTest` (FR-34 cart actions; ADR-0011, including
  one REST case `[FR-34][ADR-0011][ADR-0004]`), `CartLookupFailureContractTest` (FR-74; ADR-0015),
  `CartApiContractTest` (FR-75 cart; ADR-0004).
- Prices come from `Populate-UTF8.xml` (lines cited). Totals were worked out by hand in comments.

**Not testable in this slice or left open**
- FR-56, "if no purchasable line remains, checkout behaves as an empty cart": this needs a signed-on checkout
  (`order` slice), but the §13 map lists FR-56 under `cart` only. Not tested; raised with the owner.
- FR-54 field message: `cart.quantity.max` is a new, base-only text with no legacy evidence. The test checks the
  re-render (200, not 302) and the unchanged line, not the wording.
- FR-56 "marked not purchasable": the marker's markup and text are not specified. The test checks the en_US text
  and the missing price.

**Test evidence**
- Red, with `-Dcontract.pending=shared,catalog,signon,customer,order` (pom unchanged): 40 tests, 39 failures and
  1 error. The causes: 404 instead of 302/200 (no endpoints), and the seam context fails to load (no
  `CatalogService` bean).
- `./mvnw clean verify` with all six slices pending: BUILD SUCCESS, Surefire 81 tests, 0 failures.

## 2026-12-05 — T-CT-SIGNON: contract tests for slice `signon`

**What changed:** `app/src/test/java/com/example/petstore/contract/signon/`, all tagged `signon`. They import no
production class.
- `SignonContract` (abstract): locale switch, CSRF from the sign-on form, `j_signon_check` POST, and reading the
  redirect path and `Set-Cookie`. The legacy demo password `j2ee` (`Populate-UTF8.xml:72-84`) is a labeled demo
  constant.
- parity: `SignonContractTest` (FR-21, 22, 23, 24 [signon_welcome.screen], 29, 31 [sign-on form], 32, 33, 38,
  52), `SignonTextContractTest` (FR-19: signon, signon_error, signon_welcome, signoff, duplicate_account × 3
  locales).
- deviation: `SignonFixesContractTest` (FR-26 ADR-0010; FR-27 and FR-28 ADR-0009; FR-30 ADR-0014; FR-34
  [signoff.do] ADR-0011; FR-37 ADR-0012), `CsrfApiContractTest` (FR-75 [csrf]; ADR-0004).
- FR-24's server-side forward is asserted with MockMvc `forwardedUrl("/signon.screen")` and no `Location`.
  MockMvc does not run the forward itself.

**Not testable in this slice or left open**
- FR-30 URL-encoding of the `bp_signon` value: the demo usernames have no characters that need encoding, and a
  new user can only be created through `createcustomer.do` (`customer` slice). Only HttpOnly and SameSite=Lax are
  tested.
- FR-37 "creates nothing": step 1 never creates a user (ADR-0009), and "no pending registration" is only
  observable through `create_customer.screen` (`customer` slice). The test checks that the sign-up form is
  re-rendered and that the create-customer form is not shown. Field-error wording uses new keys (§8) with no
  legacy evidence, so it is not asserted.
- FR-24 for `customer.screen`, `customer.do` and `enter_order_information.screen` belongs to the `customer` and
  `order` slices (§13 map).

**Test evidence**
- Red, with `-Dcontract.pending=shared,catalog,cart,customer,order` (pom unchanged): 55 tests, 55 failures, all
  404 instead of 302/200 (no endpoints).
- `./mvnw clean verify` with all six slices pending: BUILD SUCCESS, Surefire 81 tests, 0 failures.

## 2026-12-05 — T-CT-CUSTOMER: owner decisions before writing the tests

**Gaps found** (prime directive):
- No doc stated the HTML field names of the account forms. design-spec §3 uses `_a`/`_b` for `order.do`, which
  matches the legacy names.
- FR-56's clause "if no purchasable line remains, checkout behaves as an empty cart" needs a signed-on checkout,
  but the §13 map listed FR-56 under `cart` only, so T-CT-CART could not test it.

**Owner decisions**
- The account, order and sign-up forms keep the legacy field names. They are listed in design-spec §8.
- FR-56 [empty checkout] is added to the `order` row of the §13 FR → slice map and is tested in T-CT-ORDER
  (deviation, ADR-0020).

## 2026-12-05 — T-CT-CUSTOMER: contract tests for slice `customer`

**What changed:** `app/src/test/java/com/example/petstore/contract/customer/`, all tagged `customer`. The only
production imports are the contract-surface `UserRegistration` (FR-41 seam) and Spring's
`DataAccessResourceFailureException`.
- `Pages` gained `options`/`selected` for `<select>` (support addendum), with the new unit test class
  `testsupport/PageSelectTests` (2 tests). The tests ran red (compile failure) first, then green.
- `CustomerContract` (abstract): sign-on, sign-up step 1 and step 2, account update with the legacy field names,
  j2ee's seed account (`Populate-UTF8.xml:116-142`), and a distinct test account. Tests that change an account
  sign up their own user, so the seeded demo accounts stay unchanged for tests running in random order.
- parity: `AccountContractTest` (FR-13, 18, 24 [customer.screen, customer.do], 31 [create-customer form], 35, 36,
  42, 43), `AccountTextContractTest` (FR-19: create_customer, customer, update_customer, mylist × 3 locales).
- deviation: `AccountFixesContractTest` (FR-25 ADR-0010; FR-39 and FR-40 ADR-0009; FR-44 and FR-45 ADR-0013;
  FR-46, 47 and 48 ADR-0016), `SignUpFailureContractTest` (FR-41; ADR-0009), `AccountApiContractTest`
  (FR-75 account; ADR-0004).

**Findings and limits**
- FR-31: the legacy demo card number on the create form, `0100-001-0001` (`create_customer.jsp:134`), has 11
  digits, but design-spec §8 requires 12–19. Submitting the pre-filled form unchanged would fail validation.
  Raised with the owner; no test depends on submitting it.
- FR-13 "up to 10 products": the largest category (DOGS) has 6 products, so the limit cannot be observed.
- FR-46 and FR-47 field-error wording uses new keys (§8) with no legacy evidence. The tests check the re-render,
  the kept values and the unchanged account.
- FR-42 expiry: the separator format is not specified. The test accepts `04/04` with or without spaces, as
  legacy showed `month / year` (`customer.jsp:141`).
- FR-40: the response to `createcustomer.do` without a valid pending sign-up is not specified, so it is not
  asserted. The test checks that the session never shows j2ee's account and that j2ee's password is unchanged.

**Test evidence**
- Red, with `-Dcontract.pending=shared,catalog,cart,signon,order` (pom unchanged): 63 tests, 62 failures and 1
  error. The causes: 404 instead of 302/200/401 (no endpoints), and the seam context fails to load (no
  `UserRegistration` bean).
- `./mvnw clean verify` with all six slices pending: BUILD SUCCESS, Surefire 83 tests, 0 failures.

## 2026-12-05 — T-CT-ORDER: contract tests for slice `order` and the browser journeys

**Owner decision:** `contract.e2e` is compiled only in the `e2e` profile. `app/pom.xml` has a compiler
`testExclude` in the default build, which the profile overrides. Recorded in an ADR-0022 addendum and design-spec
§13.

**What changed:** `app/src/test/java/com/example/petstore/contract/order/` and `contract/e2e/`, all tagged
`order`. The only production imports are contract-surface types: `PurchaseOrderOutbox` and `PlacedOrderDocument`,
plus `OrderEvents` and `OrderIdAllocator` as failure seams.
- `OrderContract` (abstract): sign-on, cart, `order.do` with the legacy `_a`/`_b` names, and a PurchaseOrder reader
  that validates against `contract/dtd/` (JDK JAXP, classpath-only entity resolver), with XPath helpers.
- parity: `CheckoutContractTest` (FR-24 [enter_order_information.screen], FR-58, 59, 63),
  `OrderIdContractTest` (FR-60, one method: 10011 then 10012), `RollbackHandOffContractTest` (FR-64, seam
  `OrderEvents`), `CheckoutTextContractTest` (FR-19 checkout screens × 3 locales).
- deviation: `EmptyCartOrderContractTest` (FR-61, ADR-0006, one method), `CheckoutRulesContractTest` (FR-25
  [order.do] ADR-0010; FR-56 [empty checkout] ADR-0020; FR-57 [order and XML total] ADR-0017; FR-62 ADR-0016;
  FR-65 and FR-67 ADR-0007; FR-68 ADR-0008), `CheckoutFailureContractTest` (FR-66, ADR-0007, seams
  `OrderIdAllocator` and `OrderEvents`), `OrderApiContractTest` (FR-75 orders; ADR-0004).
- e2e (`-Pe2e`): `CheckoutJourneyContractTest` (FR-59: browse → cart → sign on → checkout) and
  `SignUpAndLocaleJourneyContractTest` (FR-39 sign-up; FR-16 locale switch).
- Expected values: the seed (`Populate-UTF8.xml`, lines cited), the legacy JSPs and DTDs, ADR-0008's dummy card,
  and the fixed clock. Totals were worked out by hand. Order IDs are asserted exactly only in the two
  single-method classes, because each class starts from a fresh database and methods run in random order.

**Not testable or left open**
- FR-66 "cart read" failure and "listener failure after commit does not reach the user": §13 has no seam for
  either (only `OrderIdAllocator` and `OrderEvents`). Not tested.
- FR-68 "masked in the event": the event is not observable black-box, and seams are for failure injection only.
  Only the XML is tested.
- FR-67 zone: the configured zone is not varied (test profile UTC), so only the fixed-clock date is asserted.
- FR-58 state/country pre-fill: legacy pre-filled only the text inputs (`enter_order_information.jsp:57-320`), so
  the selects' pre-selection is not asserted. Their option values follow design-spec §8.
- The journeys were not run in a browser: they are tag-excluded while `order` is pending, so no browser was
  downloaded.

**Test evidence**
- Red, with `-Dcontract.pending=shared,catalog,cart,signon,customer` (pom unchanged): 47 MockMvc tests, 47 errors.
  The causes: no `PurchaseOrderOutbox` bean (constructor parameter not resolved), and the seam contexts fail to
  load. Journeys (`-Pe2e`, Failsafe): 3 errors for the same reason. The meta-test passed over the e2e classes.
- `./mvnw clean verify` with all six slices pending: BUILD SUCCESS, Surefire 83 tests, 0 failures.
- `./mvnw clean verify -Pe2e` with all six slices pending: BUILD SUCCESS, Surefire 83 tests, Failsafe 0 run.

## 2026-12-05 — Contract-suite review: owner decisions and fixes

The reviewer subagent reviewed the contract suite (commits 2e7c3e5..f9b1edf) and requested changes: four
blockers (B1–B4), seven should-fix findings (S1–S7) and four nits (N1–N4). The owner was interviewed and decided:
- **Scope:** fix all blockers, S1, S2, S5, S7 and the nits, then re-run the reviewer.
- **S3 field errors:** in en_US, assert the English base-bundle text (ADR-0016 addendum; design-spec §8).
- **S4 FR-40:** the session ends signed on as the new user (ADR-0009 addendum).
- **docs/tasks.md:** an uncommitted change that un-ticked T-CT-CART..ORDER was discarded; the tasks stay done.
- **Q1:** keep 405 for `GET cart.do?action=…`; design-spec §2 note for T-CART.
- **Q2:** the §3 cart flow calls `item(id, locale)` per line (matches the contract surface and the FR-74 seam).
- **Q4:** FR-20 is checked per slice: the §13 map gains FR-20 [<slice> screens] for every slice.

**Fixes**

| Finding | Change |
|---|---|
| B1 | FR-33 signs on as `j2ee-ja` and asserts ja texts that exist (`signoff.thanks`, `signoff.come_again`); ja has no `signoff.heading` (`empty-keys.tsv`). |
| B2 | `SignonContract.demoUser(locale)`; FR-22 checks "not forwarded to sign-on"; `SignonTextContractTest` signs on as each locale's demo user. |
| B3 | Order tests read their own document by order ID (`OrderContract.orderDocument`, `OutboxAwait.document`) and compare "nothing handed off" with a baseline (`staysAt`); FR-63 checks exactly one new document. |
| B4 | `CartApiContractTest` sends the page form's token in `X-CSRF-TOKEN`; `GET /api/v1/csrf` stays with signon. |
| S1 | FR-63 asserts the `locale` attribute is specified, and a ja_JP order carries `locale="ja_JP"`. |
| S2 | The reset waits for in-flight hand-offs (Modulith `EventPublicationRegistry`) before cleaning; the order-placing text tests wait for their own hand-off. |
| S3 | FR-37, FR-46, FR-47, FR-54 and FR-62 assert the field error (base text by key). |
| S4 | FR-40 asserts the session shows aud2user's own account and aud2user can sign on. |
| S5 | The sign-up journey selects en_US explicitly. |
| S7 | The signed-on `signon_welcome` text check includes the locale's `banner.sign_out`. |
| N2 | Sign-up test passwords are labelled test values (`TEST_PASSWORD`, `pw-for-tests`). |
| N4 | FR-48 resubmit asserts the stored state `CA` is kept. |
| N1, N3 | Accepted as is (GET locale links are allowed by §2; the total is the last price, as `cart.jsp:94`). |
| Q4 | New deviation classes `CatalogUtf8ContractTest`, `CartUtf8ContractTest`, `SignonUtf8ContractTest`, `AccountUtf8ContractTest`, `CheckoutUtf8ContractTest` (ja_JP and zh_CN). |

Changing contract tests from earlier T-CT tasks was the owner's decision (fix scope above); the suite is not yet
approved or locked.

**Test evidence**
- TDD red then green for the support changes: `FlywayResetWaitTests` (3), `OutboxAwaitByIdTests` (4),
  `BaseMessagesTests` (2), `PageUtf8Tests` (2) failed to compile first, then passed.
- All contract tests with `-Dcontract.pending=none` (diagnostic, pom unchanged): 328 tests, 270 failures, 58
  errors, 0 passing against the unimplemented app.
- `./mvnw clean verify` with all six slices pending: BUILD SUCCESS, Surefire 94 tests, 0 failures (83 before).
- `./mvnw clean verify -Pe2e`: BUILD SUCCESS, Surefire 94 tests, Failsafe 0 run.
- `equivalence_matrix.py`: Pending 75, no gaps.

## 2026-12-05 — Contract-suite re-review fixes

The reviewer re-checked df7b00d: B1–B4, S1–S5, S7 and N2 resolved; one blocker in the N4 fix.
- Blocker: `AccountFixesContractTest` FR-48 used `"\bCA\b"` (a backspace in a Java string, not a word boundary),
  so it could never pass; now `"\\bCA\\b"`. With `-Dcontract.pending=none` the test fails for the expected reason
  (404, no app yet).
- FR-22 now also asserts a positive sign-on marker: `banner.sign_out` in the user's own locale
  (`Populate-UTF8.xml:110,139,168,197`).
- `Pages.utf8Html` and the shared FR-20 test require exactly `text/html` (`equalsTypeAndSubtype`), with a new
  `PageUtf8Tests` case for `text/*`.
- The tautological `document(...).orderId()` checks now assert the document's `UserId`; `OrderApiContractTest` uses
  `handedOff()`; the shared FR-20 Javadoc names the per-slice classes.
- Open for the owner: FR-20 per slice leaves out `signoff`, `duplicate_account` and `mylist` (reviewer finding 2);
  `BaseMessages` reads production `messages.properties`, so a later text change moves the expected value
  (reviewer question 1); the reset's fail-fast message could name the publications (finding 8, optional).
- `./mvnw clean verify` and `clean verify -Pe2e`: BUILD SUCCESS, Surefire 94 tests, 0 failures; Failsafe 0 run.

## 2026-12-05 — Contract suite: last owner decisions before approval

- **FR-20 per slice:** keep the representative subset. The `*Utf8ContractTest` classes cover the main screens of each
  slice in ja_JP and zh_CN; `signoff`, `duplicate_account` and `mylist` are left out on purpose (their text is
  covered by the FR-19 tests, and all of them render through the same layout and encoding).
- **Field-error texts:** keep reading `messages.properties`. A wording change in an implementation task changes the
  expected text, even after the lock; the key is the contract. Noted in design-spec §8.
- **Reset failure message:** `FlywayResetExtension` now names the test class and each stuck publication (ID, event
  type name, target identifier; no event contents). `FlywayResetWaitTests` has a new case; the message builder is
  null-safe.
- Next step chosen: fix and commit only; no third review.
- `./mvnw clean verify` and `clean verify -Pe2e`: BUILD SUCCESS, Surefire 95 tests, 0 failures; Failsafe 0 run.

## 2026-12-05 — T-CT-APPROVE: contract suite approved

The owner approved the contract suite (`app/src/test/java/com/example/petstore/contract/**` and
`app/src/test/resources/contract/**`) and asked for this commit. The owner then removes `.claude/TESTS_UNLOCKED`,
which locks the folders (the marker is git-ignored).

**Acceptance evidence**
1. FR coverage: a scan of every `@DisplayName` (wrapped annotations included) finds all of FR-01–75, each under
   its slice tag.
2. Reviewer: two review rounds. The first found blockers B1–B4 (fixed in df7b00d). The second found one blocker, the
   FR-48 regex, fixed in aa5a5cc. The reviewer did not re-check that fix or the later commit d27576f; the owner
   accepted this and approved the suite.
3. Commit: "test: approved contract suite".
4. `./mvnw clean verify` and `clean verify -Pe2e` with all six slices pending: BUILD SUCCESS, Surefire 95 tests,
   0 failures; Failsafe 0 run (d27576f).

**From here:** slice tasks (T-SHARED onward) start by removing their tag from `contract.pending`. The contract folders
are locked; a contract test that looks wrong is raised with the owner, never edited.

## 2026-12-05 — T-SHARED: cross-cutting web layer

**What changed**
- `contract.pending` is now `catalog,cart,signon,customer,order` (`shared` removed first). JaCoCo enforcement is on
  (`jacoco.haltOnFailure=true`, 80% line / 70% branch).
- `shared` API: `Money` (scale per currency, `HALF_EVEN`, `plus` rejects mixed currencies), `Currencies`, `ScreenPaths`
  (the 16 `*.screen` names), `CurrentLocale`.
- `shared.internal`: `PetstoreLocaleResolver` (session locale, one-request `?locale=` override, no `Accept-Language`),
  `RequestCurrentLocale`, `LocaleSettings` (`petstore.locales` / `default-locale`), `ReturnTarget` (allow-listed return
  path), `LandingController`, `ChangeLocaleController`, `GeneralErrorController`, `HtmlExceptionHandler`,
  `RestExceptionHandler`, `ErrorBody`, `CorrelationIdFilter` + `UuidCorrelationIdSupplier`, `LayoutAdvice`,
  `MoneyDialect` (`#money.format`), `SharedWebConfig` (also the production `Clock`, from `petstore.time-zone`).
- Templates `shared/layout`, `shared/not_found`, `shared/general_error`. `application.yml` gains `spring.messages.*`
  (UTF-8, `fallback-to-system-locale: false`).
- Docs: design-spec §10 "As built (T-SHARED)" (template folders, handler precedence, `CurrentLocale`, `referring_screen`).
- No new dependency; no ADR needed (every choice is inside ADR-0003, 0015, 0017, 0018, 0027).

**Decisions inside the existing design (flag if you disagree)**
- `ChangeLocaleController` takes `ObjectProvider<CurrentLocale>`. Reason: the earlier `SecurityConfigTests` is a
  `@WebMvcTest` that scans every controller but not `@Configuration`, so a plain dependency would have broken it, and
  earlier unit tests are not to be edited.
- REST validation `fields` carry the message key, read from the violation's template, because Boot's validator has
  already resolved the text from `messages.properties`.
- Spring MVC's own client errors (missing parameter, type mismatch, unsupported media type) return their own 4xx, not the
  500 catch-all. Owner decision, taken on the condition that it contradicts nothing decided earlier; checked (no contract
  test expects a 500 for such errors). Recorded as an addendum to ADR-0015 and a new row in design-spec §10. JSON `Error`
  under `/api/`, empty body for HTML. Four new cases in `SharedWebTests` (red at 500, then green). Owner confirmed: no localized body for the HTML 400 or 415.

**Handover to later slices**
- T-CATALOG: its `sidebarCategories` advice does not run for error pages (see design-spec §10 as built); decide there.
- Every module advice for its own exception must be `@Order(HIGHEST_PRECEDENCE)`.
- The right column (MyList) and advice-banner row of the layout are empty slots for T-CUSTOMER.

**Test evidence**
- Before implementing: the four `contract.shared` classes (21 tests) all failed, 404 where a 302/404 page was expected
  (no routes yet). After: 21 of 21 pass (`LandingContractTest` 2, `LocaleReturnContractTest` 8,
  `NotFoundContractTest` 8, `Utf8ResponseContractTest` 3).
- New unit tests, written first (they did not compile until the classes existed): `MoneyTests`, `CurrenciesTests`,
  `ScreenPathsTests`, `ReturnTargetTests`, `LocaleSettingsTests`, `PetstoreLocaleResolverTests`,
  `RequestCurrentLocaleTests`, `CorrelationIdFilterTests`, `UuidCorrelationIdSupplierTests`, `MoneyFormatTests`,
  `MoneyDialectTests`, `ConfigurationValuesTests` (NFR-22), `TemplateScanTests` (NFR-23), `ClockConfigTests`, and
  `SharedWebTests` (21 cases: handler order NFR-16, JSON errors, layout, landing, locale change).
- `cd app && ./mvnw spotless:apply && ./mvnw -q verify`: BUILD SUCCESS. 243 tests, 0 failures, 0 errors, 0 skipped.
  JaCoCo (gate now on): line 219/237 = 92.4%, branch 73/86 = 84.9%.
- No file under `contract/` was touched.

**Demo walkthrough** (`PETSTORE_CARD_KEY=<any demo value> ./mvnw spring-boot:run -Dspring-boot.run.profiles=test`
from `app/`; checked with curl on port 18080)
- Works: `GET /petstore/` and `/petstore/index.jsp` give 302 to `main.screen`. `GET changelocale.do?locale=ja_JP` with a
  `Referer` of `cart.screen` gives 302 to `/petstore/cart.screen`. An unknown path (`/petstore/zz.screen`) shows the
  localized 404 in the layout, UTF-8, in the session locale (ja: カート, 検索), without the path. `/petstore/general_error.screen`
  shows the page with a reference ID. `/petstore/api/v1/nothing` gives the JSON `Error` with a correlation ID. A POST with
  no CSRF token gives 403.
- Still dead until their slice: `main.screen`, `category/product/item/search.screen` and the sidebar category list
  (T-CATALOG, so the landing redirect ends in a 404 for now); `cart.do` / `cart.screen` (T-CART); `signon_welcome.screen`,
  `signoff.do`, `createuser.do` (T-SIGNON); `customer.do` and the account screens (T-CUSTOMER);
  `enter_order_information.screen`, `order.do` (T-ORDER). Every banner link points at one of these.

## 2026-12-05 — T-CATALOG: browse, search, seed

**What changed**
- `contract.pending` is now `cart,signon,customer,order` (`catalog` removed first).
- Flyway: `V10_0__catalog_schema.sql` (`db/migration`) and `V10_1__catalog_seed.sql` (`db/seed`, dev/test only), the seed
  generated once from `Populate-UTF8.xml` (5/16/28 and 15/48/83 rows; EST-15 has no ja_JP row, as in legacy).
- `catalog.internal`: entities and `CatalogRepository` (+ `ItemSearch`/`ItemSearchImpl`), `DefaultCatalogService`,
  `PageParams`, `Keywords`, `OffsetLimit`, `PageNav`, `ItemRow`/`ItemMapper`, `SidebarAdvice`, `CatalogController`
  (main, category, product, item, search), `CatalogApiController` (`/api/v1` categories, products, items, item, search)
  with `PageBody`, `ItemBody`, `MoneyBody`.
- Templates `catalog/{main,category,product,item,search,fragments}.html`. `main.screen` is one inline SVG with five
  labeled regions linking to `category.screen?category_id=X` (ADR-0025). Add to Cart is a POST form (ADR-0011).
- Docs: design-spec "As built (T-CATALOG)" (after §10); `tasks.md` ticked. No new dependency, no ADR (all inside
  ADR-0005, 0019, 0025).

**Decisions inside the existing design (flag if you disagree)**
- Sidebar on error pages (left open by T-SHARED): `SidebarAdvice` also stores the list as a request attribute, so a
  controller-raised 404 shows the sidebar. **Gap:** an unknown path or a 405 has no controller, so no sidebar there. §10
  says the 404 uses the standard layout; the contract tests only check the banner. Say if you want that closed (an
  interceptor would do it).
- Items and search results are ordered by item ID; legacy had no `ORDER BY`.
- `count=0` falls back to 2 (the design says "negative"); a start beyond the end of a known category/product is an empty
  page, not a 404.
- The legacy home map's sixth area (a second BIRDS region) is not reproduced.

**Earlier unit tests touched (with owner approval, test-only, no assertion changed)**
- `SharedWebTests` and `SecurityConfigTests` are `@WebMvcTest` slices; they now scan catalog's controllers and advice, which
  need a `CatalogService` and a `CurrentLocale`. Both import the new `testsupport/CatalogSliceStubs` (an empty catalog).
  Later slice tests will need the same import.

**Test evidence**
- Before implementing (`catalog` tag removed, seed and schema absent, clean build): 81 catalog contract tests ran,
  74 failed and 1 errored. The other 6 passed without the catalog (not itemized). The failures were 404 where the
  screens were expected.
- After: 83 of 83 catalog contract tests pass (`BrowseContractTest`, `SearchContractTest`, `SearchRulesContractTest`,
  `NotInLocaleContractTest`, `LocaleContractTest`, `CatalogTextContractTest`, `CatalogUtf8ContractTest`,
  `EscapingContractTest`, `GeneralErrorContractTest`, `NoPopulateContractTest`, `CatalogApiContractTest`).
- New unit tests, written before the production code (they did not compile until the types existed; I did not run them
  red separately): `PageParamsTests`, `KeywordsTests`, `OffsetLimitTests`, `PageNavTests`, `ItemMapperTests` (NFR-21),
  `DefaultCatalogServiceTests`, `SidebarAdviceTests`, `CatalogSeedTests` (counts, NFR-08), `CatalogNoSeedInProdTests`
  (no demo data in prod, NFR-08). `open-in-view=false` (NFR-09) is covered by the existing `TestProfileContextTests`.
- `cd app && ./mvnw spotless:apply && ./mvnw verify`: BUILD SUCCESS. 395 tests, 0 failures, 0 errors, 0 skipped. JaCoCo:
  line 440/463 = 95.0%, branch 125/142 = 88.0%.
- No file under `contract/` was touched. `./mvnw verify -Pe2e` was not run (no e2e journey is in this slice).

**Demo walkthrough** (`PETSTORE_CARD_KEY=<any demo value> ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` from
`app/`, then http://localhost:8080/petstore/). Checked by curl on port 18080: the landing redirect, the home map links, the FISH
  listing, KOI search, the ja_JP JSON item, the NOPE item 404 with the sidebar, and `/Populate`. The rest of this list
  is covered by the contract tests, not by hand. The app was not restarted after the final template-comment tweak.
- Works: `/petstore/` redirects to `main.screen`, which shows the SVG map with Birds, Fish, Dogs, Reptiles and Cats
  linking to `category.screen?category_id=…`, and the sidebar with the five categories by name. `category.screen?category_id=FISH`
  lists Angelfish and Goldfish with a Next link (`start=2`); Next shows Koi and Tiger Shark with Previous.
  A product page lists its items with list price and Add to Cart; an item page shows image, both prices (EST-1: 16.50 and
  10.00 USD). `search.screen?keywords=KOI` finds EST-4 and EST-5 (case-insensitive, unit cost shown); `%` matches all 28.
  The locale flags switch to ja_JP/zh_CN: names and prices change (EST-1 ja_JP: 1951 JPY). `item.screen?item_id=NOPE`
  and ja_JP `EST-15` give the localized 404 with the sidebar. `/petstore/Populate` is 404.
  `/petstore/api/v1/items/EST-1?locale=ja_JP` returns JSON with money as amount and currency.
- Still dead until their slice: Add to Cart, Cart and `cart.do` (T-CART, so the button posts to a 404 page);
  Sign in, `signon_welcome.screen`, `signoff.do` (T-SIGNON); Account and `customer.do` (T-CUSTOMER);
  `enter_order_information.screen`, `order.do` (T-ORDER). The banner links to all of them.

---

## 2026-12-05 — T-CART: session cart

**What changed**
- `cart` module: public `CartService`, `CartView`, `CartLine`; internal `Cart` (serializable `LinkedHashMap`, one per
  HTTP session through a `@SessionScope` proxy), `DefaultCartService`, `CartTotals` (the only total calculation),
  `Quantity`/`QuantityUpdate` (parsing and the 999 cap), `CartController` (`cart.screen`, `cart.do`), `CartApiController`
  (`/api/v1/cart`, `/items`, `/items/{itemId}`) and `templates/cart/cart.html`.
- Cart actions are POST only. A GET on `cart.do` with an `action` throws `HttpRequestMethodNotSupportedException`, so it
  answers 405 (design-spec §2 note). The Remove buttons are POST forms placed outside the update form.
- Lines are priced at list price from `catalog` at view time. A line with no row in the locale falls back to the en_US
  text, with no price, `purchasable=false`, and is left out of the total (ADR-0020 addendum). A failing lookup is not
  caught, so it reaches the 500 page (FR-74).
- Tag `cart` removed from `contract.pending` in `app/pom.xml` (now `signon,customer,order`).
- Decisions within the written rules (no new ADR):
  - On `update`, a quantity above 999 leaves that line unchanged and shows `cart.quantity.max` (200 re-render). Other
    valid lines in the same request are applied.
  - `update` or `PATCH` for an item that is not in the cart is ignored, so it cannot bypass the unknown-item 404 rule.
  - Two new base-bundle keys, `cart.quantity.required` and `cart.itemId.required`, for API request validation (OOS-12).

**Files touched**
- Added: `app/src/main/java/com/example/petstore/cart/{CartService,CartView,CartLine}.java`;
  `cart/internal/{Cart,CartApiController,CartBody,CartController,CartTotals,DefaultCartService,Quantity,QuantityUpdate,SessionCartConfig}.java`;
  `templates/cart/cart.html`; unit tests `cart/internal/{CartTests,CartTotalsTests,DefaultCartServiceTests,QuantityTests,QuantityUpdateTests}`;
  `testsupport/CartSliceStubs.java`.
- Modified: `app/pom.xml` (`contract.pending`), `messages.properties` (2 keys), `docs/tasks.md`, this file.
- **Earlier unit test touched (with owner approval, test-only, no assertion changed):** `SecurityConfigTests` now also
  imports `CartSliceStubs`. `@WebMvcTest` slices scan every controller, so they need a `CartService`. Later slice tests
  may need the same import.
- Nothing under `contract/` changed. `legacy/` unchanged.

**Test evidence**
- Before implementing (`cart` tag removed): the cart contract classes failed on 404 (routes missing), for example
  `CartContractTest` 12 of 12, `CartApiContractTest` 6 of 6, `CartRulesContractTest` 7 of 7.
- After: all 41 cart contract tests pass. 32 new unit tests, written before the production code (they did not compile
  until the types existed; not run red separately), all pass.
- The first full `verify` had 5 errors in `SecurityConfigTests` (missing `CartService` bean in the web slice); fixed as
  above.
- `cd app && ./mvnw spotless:apply && ./mvnw verify`: BUILD SUCCESS, 469 tests, 0 failures, 0 errors, 0 skipped. JaCoCo
  (`target/site/jacoco/jacoco.csv`): line 554/578 = 95.8%, branch 155/178 = 87.1%.
- `./mvnw verify -Pe2e` not run (no e2e journey is in this slice).

**Demo walkthrough** (`PETSTORE_CARD_KEY=<any demo value> ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` from
`app/`, then http://localhost:8080/petstore/). Checked by curl on port 18080: add EST-1 (302), GET `cart.do?action=purchase`
(405), add `NOPE` (404), `cart.screen` shows quantity field `itemQuantity_EST-1` and 16.50 twice (line and total), API
PATCH quantity 1000 gives 400 with `fields.quantity=cart.quantity.max`. The rest is covered by the contract tests.
- Works: Add to Cart on the item, product and search pages posts to `cart.do` and lands on `cart.screen`. The banner Cart
  link shows the cart. There you can change quantities and press Update Cart (0, negative or text removes the line; above
  999 shows a message), press Remove, and switch the locale to see lines re-priced (EST-15 stays in en_US text with no
  price after switching to ja_JP). `/petstore/api/v1/cart` and its item endpoints share the session cart (send
  `X-CSRF-TOKEN` on writes).
- Still dead until their slice: Check Out (`enter_order_information.screen`, T-ORDER); Sign in, `signoff.do` (T-SIGNON);
  Account and `customer.do` (T-CUSTOMER).

---

## 2026-12-06 — T-SIGNON: sign-on, sign-off, sign-up step 1

**What changed**
- `signon` module. Public API: `SignedOn` (event), `PendingRegistration` (session helpers, `toString` hides the hash),
  `DuplicateUsernameException`, `SignOnUrls`; `UserRegistration` now implemented. Internal: `SecurityConfig` (form login on
  `j_signon_check`, forward entry point to `signon.screen`, `HttpSessionRequestCache` without `continue`, protected paths of
  ADR-0010, `changeSessionId`, CSRF with the session repository, 401 JSON entry point for `/api/**`), `SignOnSuccessHandler`
  (publishes `SignedOn`, writes or deletes `bp_signon`), `BpSignonCookie`, `SignOnController` (`signon.screen`,
  `signon_error.screen`, `signon_welcome.screen`, POST `signoff.do`, POST `createuser.do`), `SignUpForm` (Bean Validation, message
  keys), `SignOnPrefill` (ADR-0026), `CsrfApiController` (`/api/v1/csrf`), `JdbcSignonUsers`/`SignonUsers`,
  `DefaultUserRegistration`, `RepositoryUserDetailsService` (Boot no longer generates a password), `DemoAccounts`, `V30_1__DemoUsers`.
- Flyway `V30_0__signon_schema.sql`; `db/seed/demo-accounts.yml` (labeled demo values); templates under `templates/signon/`.
- Tag `signon` removed from `contract.pending` (now `customer,order`).

**Decisions within the written rules (no new ADR)**
- `createuser.do` on success saves the `PendingRegistration` and forwards, as a GET, to `/create_customer.screen` (404 until
  T-CUSTOMER). **T-CUSTOMER must revisit this:** its contract tests expect `createuser.do` itself to return 200 with the
  `create_customer` body (`CustomerContract.java:114`), and MockMvc does not follow forwards, so it should render the view directly.
- `signon.screen` accepts GET and POST, because the forward for an anonymous POST (for example `order.do`) keeps its method.
- Demo pre-fill keys: `petstore.demo.username` and `petstore.demo.password` in `application-dev.yml` and `application-test.yml`
  (labeled demo values; design-spec §9 named the prefix only).
- The Java seed class is `V30_1__DemoUsers` (Flyway's naming rule), not `DemoUsers`.
- `bp_signon` sets no Path (legacy set none); Secure comes from `server.servlet.session.cookie.secure` (true in `prod`).
- HSTS is Spring Security's default (sent on secure requests), checked in `prod` by `ProdHardeningIntegrationTests`.
- `DuplicateUsernameException` has no exception advice yet: `createuser.do` returns the `duplicate_account` view directly. The
  advice (HTML) and the 409 REST mapping belong to T-CUSTOMER, where `createcustomer.do` first throws it.
- `catalog/main.html` got `th:fragment="map"` so `signon_welcome` reuses the home map (no behavior change).

**Owner decision: contract-test change (unlocked by the owner)**
- Finding: the two FR-22 cases for `j2ee-ja` and `j2ee-zh` asserted the banner in the user's own locale. That is FR-18, mapped to
  the `customer` slice (design-spec §13), which `signon` cannot depend on. Option 1 chosen: in
  `SignonContractTest.demoUsersSignOn` the banner assertion is now "Sign out in any of the three locales". The locale itself is
  asserted by `AccountContractTest` "[FR-18] sign-on sets the locale from the profile's preferred language" (customer slice).
  Only that one assertion changed; no test was disabled or removed.

**Files touched**
- Added: the files listed above under `app/src/main/java/com/example/petstore/signon/`, `db/migration/V30_0__signon_schema.sql`,
  `db/seed/demo-accounts.yml`, `templates/signon/*`; unit and integration tests `signon/PendingRegistrationTests` and
  `signon/internal/{ApiAuthenticationEntryPoint,BpSignonCookie,DemoAccounts,ProdHardeningIntegration,ProtectedPaths,SignOnPrefill,SignOnSuccessHandler,SignUpForm,SignonDataIntegration}Tests`.
- Modified: `app/pom.xml`, `signon/internal/SecurityConfig.java`, `application-dev.yml`, `application-test.yml`,
  `templates/catalog/main.html`, the one contract assertion above, `docs/tasks.md`, this file.
- `SecurityConfigTests` (earlier task) unchanged and still passes. `legacy/` unchanged.

**Test evidence**
- Before implementing (`signon` tag removed): 56 of 61 signon contract tests failed, mostly 404 (routes missing) and missing forward.
- After: all 61 signon contract tests pass. 63 new unit/integration tests (written before or with the code; the failing-first run
  was the contract suite).
- `cd app && ./mvnw spotless:apply && ./mvnw verify`: BUILD SUCCESS, 599 tests, 0 failures, 0 errors, 0 skipped. JaCoCo
  (`target/site/jacoco/jacoco.csv`): line 737/771 = 95.6%, branch 193/222 = 86.9%.
- `./mvnw verify -Pe2e` not run (no e2e journey in this slice).
- Acceptance 7: `SignonDataIntegrationTests.ourUserStoreIsTheOnlyUserDetailsService...` checks the only `UserDetailsService` is
  ours, so Boot's generated-password bean backs off. The startup log line itself was not read.

**Demo walkthrough** (`PETSTORE_CARD_KEY=<any demo value> ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` from `app/`, then
http://localhost:8080/petstore/). Not run in a browser in this session; the steps are covered by the contract tests.
- Click Sign in (or open `signon_welcome.screen`): the sign-on form shows at the same URL, pre-filled with the demo account
  (dev profile). Sign In goes back to the page first requested, or to `main.screen`. A wrong password goes to
  `signon_error.screen`. Tick "Remember My User Name" to get the `bp_signon` cookie (next visit pre-fills the user name only).
- The banner then shows Sign out. Pressing it ends the session, keeps the locale, empties the cart and shows "You are signed out."
- Items in the cart before sign-on are still there after it. `/petstore/api/v1/csrf` returns `{headerName, token}`.
- Sign-up: the second form on the sign-on page rejects empty, too-long, `%`/`*` and mismatched input with a message; an existing
  name (for example `j2ee`) shows the duplicate-account page. A good new name stops at `create_customer.screen`, which is a 404
  page until T-CUSTOMER.
- Still dead until their slice: Account (`customer.do`, T-CUSTOMER), Check Out (`enter_order_information.screen`, T-ORDER).
  The ja/zh demo users sign on but the locale does not switch to their profile until T-CUSTOMER (FR-18).

## 2026-12-06 — T-CUSTOMER: account, sign-up step 2, encrypted card, my list and banner

**Owner decisions (prime directive stops)**
- **Card key encoding and length (task AC2).** Options offered: Base64 256-bit, Base64 128-bit, hex 256-bit. **Owner chose
  Base64, 256-bit.** Recorded as an addendum to ADR-0013 and in design-spec §11. Stored format: 12-byte nonce, then ciphertext
  and 128-bit tag, one `varbinary` value.
- **Earlier-task test literal.** The prod fail-fast makes `test-only-not-a-real-key` invalid. Owner approved changing only that
  literal, in `ProdProfileContextTests`, `ProdHardeningIntegrationTests` and `CatalogNoSeedInProdTests`, to a labeled test-only
  Base64 32-byte value (32 times the letter A). Nothing else in those tests changed.

**What changed**
- `contract.pending` is now `order`. The `customer` tag was removed first and the slice's tests were run red.
- New module code (`customer`, `customer.internal`): `CardKey`, `CardCipher`, `CardNumberConverter`, `CardCipherConfig`,
  `CustomerEntity`, `CustomerRepository`, `DefaultCustomerService`, `AccountValidator`, `LegacyFormFields`, `Options`,
  `AccountPage`, `AccountErrors`, `CreateCustomerPrefill`, `NewUserSignOn`, `CustomerController`, `AccountApiController`,
  `ProfileLocaleListener`, `ProfileLayoutAdvice`, `SignUpFormAdvice`, `BannerImages`, `DemoCustomers`, `V40_1__DemoCustomers`;
  public `CustomerService`, `CustomerView`, `ProfileView`, `AccountForm`, `ContactInfo`. Design-spec §10 "As built (T-CUSTOMER)"
  lists the choices.
- Flyway `V40_0__customer_schema.sql`; the four demo customers added to `db/seed/demo-accounts.yml`; labeled demo card key in
  `application-dev.yml` and `application-test.yml`; demo create-form values under `petstore.demo.account.*` (same files).
- Templates `templates/customer/{account_form,create_customer,edit_customer,customer}.html`; `shared/layout.html` now renders
  the `myList` and `adviceBanner` slots.
- Touched earlier-task production code, because the task requires it: `shared.internal.SharedWebConfig` (production
  `NonceSource`), `signon.internal.SignOnController` (`createuser.do` renders the view directly; the forward and its
  GET wrapper are removed, as T-SIGNON asked T-CUSTOMER to revisit), `signon.SignOnUrls` (view name constant),
  `signon.internal.SecurityConfig` (the saved-request cache is now a `RequestCache` bean, same configuration).

**Decisions within the written rules (no new ADR)**
- `createcustomer.do` and `create_customer.screen` without a pending registration: 302 to `signon.screen` (design-spec §2 rule
  for the screen; FR-40 left the POST unspecified).
- A name taken between step 1 and step 2: `duplicate_account` page, pending registration cleared. No REST mapping, because no
  REST endpoint creates users.
- Stored-value rule applied to state and country as well as to card type, month and year, so the seed account `j2ee`
  (state `CA`) can be resubmitted unchanged, as `storedValuesAreKeptOnResubmit` requires.
- My list uses the page's locale, as the `ja`/`zh` copies of `mylist.jsp` do (only the English copy sets `en_US`).
- A failed create or edit never puts the typed card number back in the form (ADR-0013 spirit; no contract test depends on it).
- The web classes use `ObjectProvider` (the `signon` precedent), and `ProfileLayoutAdvice` treats a missing `CustomerService`
  as "no profile", so the earlier `@WebMvcTest` classes load unchanged. No earlier test needed stubs.
- One flat `CustomerEntity` without `@Embeddable`s (DC-9's "one table" kept). No public `Address` type.

**Findings and limits**
- The legacy demo card on the create form, `0100-001-0001` (11 digits), fails the 12–19 digit rule. The locked FR-31 test
  requires that value in the pre-filled form, so a demo user who presses Submit unchanged sees the card-number error and must
  edit the number. Confirmed in a live run. Still open for the owner (raised in T-CT-CUSTOMER): change the rule, the contract
  value, or accept the demo friction.
- Text fields have no length rule beyond the 255-character columns; longer input is a 500 `general_error` with a correlation ID.
- FR-13 "up to 10 products": no category has more than 6, so the limit is covered by a unit test on the call, not by a screen.
- `./mvnw verify -Pe2e` not run: the E2E journeys are tagged `order`.

**Test evidence**
- Red, with `customer` removed from `contract.pending` (pom otherwise unchanged): `contract.customer.*Test`, 69 tests, 66
  failures, all 404 or missing content because no account endpoint, template or table existed. The 3 that passed do not touch them.
- Unit and integration tests, written before the code (they failed to compile first): `CardKeyTests`, `CardCipherTests`
  (round trip, fixed nonce, tamper, wrong key), `CardNumbersTests`, `CardNumberConverterTests`, `CardCipherConfigTests`
  (startup check, NFR-11), `DemoKeyConfigurationTests`, `SecureRandomNonceSourceTests`, `AccountFormTests` and
  `CustomerEntityTests` (`toString` redaction, NFR-13), `AccountValidatorTests`, `LegacyFormFieldsTests`, `OptionsTests`,
  `BannerImagesTests`, `AccountErrorsTests`, `AccountPageTests`, `CreateCustomerPrefillTests`, `NewUserSignOnTests`,
  `ProfileLocaleListenerTests`, `ProfileLayoutAdviceTests`, `DemoCustomersTests`, `CustomerDataIntegrationTests` (encrypted
  column NFR-11, atomic sign-up rollback, duplicate, keep-card), `CustomerWebIntegrationTests`.
  Three test bugs of mine were fixed in the same task (an impossible zero-length key case, a lambda authority `toString`,
  an en_US assumption about my list); no production assertion was weakened.
- After: all 69 customer contract tests pass (17 + 5 + 12 + 28 + 6 + 1).
- `cd app && ./mvnw spotless:apply && ./mvnw verify`: BUILD SUCCESS, 819 tests, 0 failures, 0 errors, 0 skipped. JaCoCo
  (`target/site/jacoco/jacoco.csv`): line 1224/1251 = 97.8%, branch 327/363 = 90.1%.
- Live check, `dev` profile, curl against `spring-boot:run`: startup without a generated password; j2ee sign-on, my list
  (RP-SN-01, RP-LI-02, no banner), account page (`****6789`, `04 / 04`), `GET /api/v1/account` JSON; sign-up step 2 with the
  demo card (error shown), then with a valid card (302 `main.screen`, ja_JP locale, FISH my list and banner).
- `legacy/` unchanged.

**Demo walkthrough** (`./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` from `app/`, then http://localhost:8080/petstore/;
the dev profile has the demo card key, so no environment variable is needed. If an older `./data/` fails Flyway validation,
delete it.)
- Sign in as `j2ee` / `j2ee` (the form is pre-filled). The home page shows My List with Rattlesnake and Iguana (favourite category
  Reptiles) and no banner. Sign in as `j2ee-ja` or `j2ee-zh`: the page switches to Japanese or Chinese (FR-18).
- Account: shows the contact data, card type, number as `****6789`, expiry `04 / 04`, the profile and an Edit link. Edit shows the
  card number field empty with `****6789` beside it. Leave it empty and save to keep the card; type another to replace it. Clear
  a required field or enter `1234` as the card to see the re-rendered form with the message. The stored `VISA` of `j2ee-ja` and
  state `CA` of `j2ee` stay selected and can be saved unchanged. After a save the locale follows the chosen language.
- Sign-up: on the sign-on page, fill the second form with a new name and password, Create New Account. The create-customer form
  shows with the demo values, including the 11-digit demo card: Submit shows the card-number error (see Findings). Enter
  `4111 1111 1111 1111`, pick a language, tick My List and banners, Submit: you are signed on as the new user and land on
  `main.screen` (or the page you first asked for), with My List and the category banner. Opening `create_customer.screen` without
  step 1 sends you to the sign-on page. Leaving after step 1 creates no user.
- API: `GET /petstore/api/v1/account` (signed on) returns the account with the masked card; anonymous gets a JSON 401.
  `PUT` needs the `X-CSRF-TOKEN` from `/petstore/api/v1/csrf`; an empty `cardNumber` keeps the card; invalid input is a 400 with `fields`.
- Still dead until T-ORDER: Check Out (`enter_order_information.screen`) and `order.do`.

## 2026-12-06 — T-CUSTOMER follow-up: 12-digit demo card on the create-customer form

**Decision (owner):** change the pre-filled demo card from `0100-001-0001` (11 digits, fails the ADR-0016 rule) to
`0100-0010-0001` (12 digits). Relaxing the rule and leaving it were the other options. The owner unlocked
`AccountContractTest` for this one expected value. Recorded as an addendum to ADR-0026.
- Files touched: `application-dev.yml`, `application-test.yml` (`petstore.demo.account.card-number`),
  `contract/customer/AccountContractTest.java` (one expected string, line 182), `CreateCustomerPrefillTests` (unit test of this
  task, same value), `docs/adr/0026-demo-credential-prefill.md`. The demo walkthrough step "Submit shows the card-number
  error" no longer applies: Submit on the pre-filled form now signs up. This resolves the open finding of the entry above.
- FR-31 stays Contract (parity); the single differing demo value is documented in the ADR instead of splitting the row.


## 2026-12-06 — T-ORDER: checkout, order IDs, OrderPlaced event, PurchaseOrder 1.1 XML

**What changed.** `order` slice built; `order` removed from `contract.pending` (now empty). Checkout, `/api/v1/orders`, the
asynchronous OPC hand-off with hardened, DTD-checked XML, the order form with validation.

**Decisions (owner)**
- `CartLine` carries `productId` and `categoryId` (options: allow `order` → `catalog`; a second view type). ADR-0020
  addendum, design-spec §1 cart row. `CartTotalsTests` helper updated with approval.
- Locked journey `SignUpAndLocaleJourneyContractTest.switchLocaleStaysOnThePage` asserted that `main.title` is visible body
  text; in legacy it is only the page `<title>` (`screendefinitions_ja_JP.xml:46`; `main.jsp` body is the image map). The owner
  unlocked the file and approved one change: line 61 now checks `page.title()`. No other contract file was edited.

**Files touched (main)**: `order/{CheckoutService,PlacedOrder,CartEmptyException,OrderIdAllocationException}`; `order/internal/*`
(checkout, allocator, events, listener, `PurchaseOrderXml`, outbox, form/validator/options, both controllers, async config);
`order` redacted `toString` on `OrderContact`, `OrderPlaced`, `PlacedOrderDocument`; `cart/CartLine`, `DefaultCartService`;
`catalog/internal/DefaultCatalogService` (`noRollbackFor`); `V50_0__order_schema.sql`; `src/main/resources/dtd/*` (byte copies of
the contract DTDs); `templates/order/*`; `application.yml` (Modulith republish); `pom.xml` (`contract.pending` empty).
Docs: design-spec "As built (T-ORDER)" and §11, ADR-0020 addendum, tasks.md.

**Findings**
- Real bug found by the first checkout with an unpurchasable line: the catalog's transactional `NotFoundException`, which the cart
  handles, marked the checkout transaction rollback-only (500). Fixed in `DefaultCatalogService`; test
  `CatalogNotFoundInTransactionTests` written red first.
- Order form lists are strict (no stored value added), so the seed state `CA` is not offered; a prefilled `j2ee` form shows
  California. Required by the locked FR-58 test (exactly three options).
- DEBUG logging of `org.hibernate` prints the stored `OrderPlaced` JSON (addresses, masked dummy card). Default INFO is clean (NFR-13 test).
- Environment: `-Pe2e` here needed `PLAYWRIGHT_NODEJS_PATH` (bundled Playwright node lacks `libatomic.so.1`) and a one-time Chromium
  download (build 1255). Not repo changes.

**Test evidence**
- Red: with `order` removed from `contract.pending`, all `contract.order.*` classes failed with `NoSuchBeanDefinitionException:
  PurchaseOrderOutbox` (no order beans). The new unit tests were written before their production classes; for the pure classes
  I did not run them red separately (they did not compile first). `CatalogNotFoundInTransactionTests` was run red.
- After: all 55 `contract.order` tests pass; 3 E2E journeys pass with `-Pe2e`.
- Unit/integration (new): `OrderRedactionTests`, `OrderIdsTests`, `InMemoryPurchaseOrderOutboxTests`, `PurchaseOrderXmlTests` (amount
  format, masking, `StreetName` rule, XXE, DTD), `DefaultCheckoutServiceTests`, `OrderFormFieldsTests`, `OrderFormValidatorTests`,
  `OrderOptionsTests`, `OrderControllerTests`, `OrderApiControllerTests`, `SequenceOrderIdAllocatorTests` (8×25 concurrent, NFR-17),
  `OrderHandOffScenarioTests` (`Scenario`, failure and resubmission, NFR-18), `OrderLoggingTests` (NFR-13), `CartLineIdsTests`,
  `CatalogNotFoundInTransactionTests`.
- `cd app && ./mvnw spotless:apply && ./mvnw -q verify`: green (945 tests, 0 failures, 0 errors, 0 skipped, counted from the
  Surefire/Failsafe XML, before the one-line test edit). JaCoCo: line 1527/1557 = 98.1%, branch 380/419 = 90.7%.
  `./mvnw -q verify -Pe2e`: green after the test edit (3 journeys, 0 failures).
- Live check, `dev` profile, curl: anonymous form shows sign-on; form prefilled; GET `order.do` 405; missing last name re-renders with
  the message; valid order shows ID 10011 and `aaa@bbb.ccc`, cart then empty, log line `Order 10011 handed off`; empty checkout shows the
  cart-empty error.
- `legacy/` unchanged.

**Demo walkthrough** (`./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` from `app/`, then http://localhost:8080/petstore/)
- Browse, add an item (for example a Fish item), open the cart, click Check Out. Sign in as `j2ee` / `j2ee`; you return to the order form.
- The form has billing and shipping blocks pre-filled from the account, state and country lists, and no card fields. Clear a required
  field and submit to see the error with your values kept. Submit valid values: "Your Order is Complete" with the order ID (the
  first order on a new database is `10011`, then `10012`) and the billing e-mail. The cart is empty afterwards. The server log shows
  `Order <id> handed off`; the PurchaseOrder 1.1 XML is held in the in-memory outbox (inspect in tests).
- Open `enter_order_information.screen` with an empty cart and submit: the cart-empty error page, and the next order still gets the next ID.
- API: `POST /petstore/api/v1/orders` with `X-CSRF-TOKEN` (from `/api/v1/csrf`) and `{billTo, shipTo}` returns 201 `{orderId, email}`;
  empty cart 409; invalid input 400 with `fields`; anonymous 401.
- No dead links remain.

## 2026-12-06 — T-ORDER review follow-up (reviewer subagent)
**Decisions (owner):** fix finding 2 (illegal XML characters) and finding 3 (state `CA`); accept finding 1 (order JSON with
addresses stays in `event_publication`, no purge) and finding 4 (legacy DTD copies in `app/`). Recorded as ADR-0007 and ADR-0016
addenda and in design-spec "As built (T-ORDER)". Findings 5 and 6 (nits): `-Pe2e` was run green by me; no change.
**Changes:** `PurchaseOrderXml.xmlSafe` drops illegal XML 1.0 characters; `OrderOptions` maps `CA/NY/TX` and adds an empty selected
option when nothing matches (states and countries); template label for that option. Tests (red first for both): `PurchaseOrderXmlTests`
(illegal characters dropped, tab and emoji kept), `OrderOptionsTests`, `OrderFormFieldsTests`. No contract file touched.
**Evidence:** `./mvnw spotless:apply && ./mvnw -q verify` green; `./mvnw -q verify -Pe2e` green (953 tests in both reports, 0 failures).

## 2026-12-06 — T-CI (workflow written; owner steps open)
**Changes:** `.github/workflows/ci.yml`: on push and pull request, JDK 21 (Temurin, Maven cache), `contract.pending` empty check,
`./mvnw verify`, `./mvnw verify -Pe2e`, `scripts/equivalence_matrix.py` and upload of `docs/equivalence-matrix.md`
(`if: !cancelled()`), and a separate Gitleaks job (`gitleaks/gitleaks-action@v2`, full history, uses `.gitleaks.toml`). Read-only token
permissions; no deployment. No contract file touched.
**Evidence (local):** `cd app && ./mvnw -q verify` green; workflow YAML parses; the pending check's `sed` yields empty on the current pom;
`equivalence_matrix.py`: parity 37/37, deviation 38/38, pending 0, gaps none. The workflow itself has not run on GitHub.
**Open (owner):** (1) push and confirm a green run; (2) Gitleaks proof (acceptance 5): on a throwaway branch, add a fake secret in a file
outside the allowlist, confirm the scan fails, delete the branch. `tasks.md` left unticked until then.
**Note:** the action choice (`gitleaks-action@v2`) is not named in the docs. It needs no license for a personal repo; an organization repo
would need `GITLEAKS_LICENSE`. Tell me if you prefer the plain binary.

## 2026-12-06 — T-CI done (owner-run evidence)
**Green run (owner push of `task/T-CI`, commit 972fda9):** Actions run 47709417814: `build` passed (contract.pending check, `verify`,
`verify -Pe2e`, equivalence matrix, artifact upload) and `gitleaks` passed.
**Gitleaks proof (acceptance 5):** throwaway branch `throwaway/gitleaks-proof` (commit 9a65772) added a fake GitHub-style token in
`scripts/testdata-proof/fake-secret.env`, outside the `.gitleaks.toml` allowlist. Actions run 47709994916: `gitleaks` failed as expected,
`build` passed. The branch is never merged and was deleted after the proof (owner).
**Follow-up (not done):** Actions deprecation warnings (`setup-java@v4`, Node 20 actions); bump versions in a later change.

## 2026-12-06 — T-CI: action versions bumped (Node 24)
`ci.yml`: `checkout` v4→v7, `setup-java` v4→v6, `upload-artifact` v4→v7, `gitleaks-action` v2→v3. Each new major declares `using: node24`
(read from its `action.yml`); the Gitleaks v3 notes say inputs and behavior are unchanged. Clears the setup-java and Node 20 warnings. The workflow
steps are otherwise unchanged. Confirmed: Actions run 47710695113 (commit 2b4397e) green, build and gitleaks; the owner reports the warnings are gone.

## 2026-12-06 — T-README: README completed
**Changes (README.md only):** replaced the interim status block with an overview and the Boot 3.5 support note (past open-source support,
no free security patches, OOS-16, ADR-0001); added a "Demo walkthrough" (browse, locale, cart, sign-on with the four demo users, account,
sign-up, checkout, sign-off, REST API, reset); updated "Build and test" (`contract.pending` now empty, how to build the equivalence matrix);
added "Continuous integration". Legacy-source note, `scripts/check-legacy.sh` and the image sections were already there and are unchanged.
**Manual walkthrough (acceptance: a fresh clone follows it to a running app):** `git clone` of branch `task/T-CI` at f83f890 into an empty
folder (no `legacy/`, no `app/data/`); `./mvnw -q package -DskipTests` then `java -jar target/petstore-0.1.0-SNAPSHOT.jar
--spring.profiles.active=dev --server.port=18081` started with no environment variable. Checked by curl: landing page; FISH lists
Angelfish and Goldfish; search `koi` finds EST-4 and EST-5; `/api/v1/items/EST-1?locale=ja_JP` returns 1951 JPY; add to cart; sign on as
`j2ee`/`j2ee` (Sign out, Rattlesnake and Iguana shown); account shows `****6789`; the order form is pre-filled; submit shows "Your Order is
Complete", ID 10011, `aaa@bbb.ccc`, empty cart, log line `Order 10011 handed off`. Not checked in a browser: sign-up, locale switch, cart
quantity edits, sign-off, and the walkthrough text for them comes from the earlier task entries and the contract tests.
**Note:** the order form's state options have values such as `California` with the label `CA`; my first scripted submit used `CA` and failed
validation, so the README says to use the form, not hand-built requests.
**Evidence:** `cd app && ./mvnw -q verify` green; `equivalence_matrix.py`: parity 37/37, deviation 38/38, pending 0, gaps none.
No code, test or contract file touched; `legacy/` untouched.

## 2026-12-06 — T-EVIDENCE: owner decisions before the reports
**Gap:** acceptance 3 said the contract diff since the approval commit `eb16626` is empty. It is not: three owner-approved edits
(`AccountContractTest` demo card, ADR-0026 addendum; `SignonContractTest` banner in any locale, T-SIGNON entry; `SignUpAndLocaleJourneyContractTest`
`page.title()`, T-ORDER entry). The docs also did not say where captured evidence lives.
**Decisions (owner):** (1) acceptance 3 now reads "contains only the owner-approved edits recorded in the plan of record"; the executive
summary shows the real diff and links each edit to its approval. (2) Evidence captures are committed under `docs/evidence/` (text outputs),
with `docs/equivalence-matrix.md`; every number in `docs/executive-summary.md` cites one of them. No ADR: process decisions, no design change.
**Files touched:** `docs/tasks.md` (T-EVIDENCE acceptance 1 and 3).

## 2026-12-06 — T-EVIDENCE: reports and executive summary
**What changed:** `docs/executive-summary.md` (new, from `docs/templates/executive-summary.md`); `docs/equivalence-matrix.md` (generated);
`docs/evidence/` (new): `repeat-verify.txt`, `contract-diff.txt`, `check-legacy.txt`, `test-summary.txt`, `coverage.txt`,
`equivalence-by-area.txt`, `audit-summary.txt`, `doc-counts.txt`, and `summarize.py`, the read-only helper that produced the four
summaries from the matrix, `requirements.md`, `audit.md` and the JUnit/JaCoCo reports. No code, test or contract file touched.
**Evidence (all at 39922c6):**
- `scripts/repeat-verify.sh 5`: 5 of 5 runs green, 953 passed and 0 failed each, identical.
- `./mvnw -q verify -Pe2e`: exit 0; 950 Surefire + 3 Failsafe tests, 0 failed, 0 skipped; 334 in the contract package. JaCoCo lines
  1542/1572 = 98.1%, branches 398/441 = 90.2% (no gate).
- `equivalence_matrix.py`: parity 37/37, deviation 38/38, pending 0, gaps none (the task's test).
- Contract diff since `eb16626` (tag `phase-5-contract-suite`): 3 files, +10 −3, the three owner-approved edits (acceptance 3 as amended).
- `scripts/check-legacy.sh`: 747 files match the baseline.
**Environment:** the first local `verify -Pe2e` errored in all 3 journeys ("Failed to create driver": Playwright's bundled Node needs
`libatomic.so.1`, missing on this WSL machine). Owner decision: the owner installed `libatomic1`; the rerun was green. No code change.
**Findings recorded in the summary:** the random test order uses one fixed seed (`20260115`), so the repeat runs prove repeatability for
one order, not independence across orders (follow-up proposed); 22 audit findings have mixed dispositions and count in each column they
name. The template's example ADR rows did not match the real ADRs and were replaced by the real ones.

## 2026-12-06 — T-IMG-MAP-LOCAL: legacy home image map with `legacy-images`
**Input:** owner request. The home map is inline SVG, so the `legacy-images` profile could not show `splash.gif` there. The owner chose:
render the legacy image map only when `legacy-images` is active (ADR-0025 addendum 2026-12-06; the alternative was to keep the SVG
everywhere).
**Applied without a question (recorded in the addendum):**
- The six legacy areas, including the second BIRDS area, as in `main.jsp:44-70`.
- Alt text from the existing `main.map.*` messages.
- Sun's copyright notice and disclaimer kept in a parser-level comment, for the markup taken from `main.jsp` (LICENSE §1b, as with the DTDs).
- `signon_welcome.screen` follows too, because it includes the same fragment.
- DC-26 wording corrected from "new same-subject GIFs" to the placeholders actually committed.

**What changed:**
- `LegacyImagesConfig.PROFILE` (one profile expression).
- New `shared.internal.LegacyImagesModelAdvice`, which adds `legacyImages = true` under that profile.
- `catalog/main.html`: the `map` fragment now wraps `<map name="petmap">` plus `<img src="images/splash.gif" usemap>` when
  `legacyImages` is set, and the unchanged SVG otherwise.

**Files touched:**
- Code: `app/src/main/java/com/example/petstore/shared/internal/LegacyImagesConfig.java`,
  `LegacyImagesModelAdvice.java` (new), `app/src/main/resources/templates/catalog/main.html`.
- Tests: `LegacyImagesModelAdviceTests`, `LegacyImageMapTests`, `DefaultHomeMapTests` (new, `shared.internal`).
- Docs: `docs/adr/0025-placeholder-images.md`, `docs/adr/README.md`, `docs/design-spec.md`, `docs/technology-guide.md`,
  `docs/image-prompts.md`, `docs/tasks.md`, `README.md`.

**Not touched:** contract tests, static images, `legacy/`.

**Evidence:**
- TDD red: `LegacyImagesModelAdviceTests` failed to compile before the advice existed.
- The new tests were green after the change.
- `cd app && ./mvnw -q verify`: exit 0, 957 Surefire tests, 0 failures (950 before, plus 7 new).
- Manual run, `java -jar … --spring.profiles.active=dev,legacy-images` on an in-memory database:
  - `main.screen` rendered the map with six areas and `/petstore/images/splash.gif`.
  - The served image was 36097 bytes, the size of the legacy file (placeholder: 3972). Byte counts only; the image was not opened.


## 2026-12-06 — T-MONGO-SPIKE (start): decisions before the spike
**Branch:** `spike/mongodb` (owner). `main` is not touched by the spike.
**Input:** owner answers at the start of the spike (ADR-0024 addendum 2026-12-06):
- order history is not included (catalog only);
- "time-boxed" means optional extra credit, done if time allows, with no fixed limit;
- the locked catalog contract tests run on MongoDB through `./mvnw verify -Pmongo`, with:
  - `spring.profiles.include=mongo`;
  - a test-scope `ContextCustomizerFactory` that adds a MongoDB Testcontainer;
  - a Flyway `afterMigrate` reload;
- the seed is a JSON file generated from V10_1. The owner chose it over copying from H2 or parsing the SQL at runtime.
**Applied without a question (recorded in the addendum):**
- Boot-BOM versions of the three dependencies;
- image `mongo:8.0`;
- Mongo auto-configuration excluded outside `mongo`;
- `$lookup` for the product name, because §14's item document has none;
- H2's default `LIKE` escape `\` mirrored in the regex;
- a drift test for the JSON seed in the default build.
**Files touched:** `docs/adr/0024-mongodb-branch-spike.md`, `docs/adr/README.md`, `docs/design-spec.md` (§14),
`docs/technology-guide.md`, `docs/requirements.md` (OOS-15), `docs/discovery/audit.md`, `docs/tasks.md`.

## 2026-12-06 — T-MONGO-SPIKE: MongoDB catalog spike (branch `spike/mongodb`)
**Input:** task T-MONGO-SPIKE, with the start decisions in the entry above (ADR-0024 addendum).
**Applied without a question (recorded in the ADR result addendum):**
- `PETSTORE_MONGODB_URI` with a credential-free localhost fallback in `application-mongo.yml`;
- an INFO log line for each seed load (reset evidence);
- the `-Pmongo` Maven profile turns off JaCoCo enforcement and Failsafe, because it runs a subset of the tests.

**What changed:**
- `MongoCatalogRepository` (`@Primary @Profile("mongo")`) implements the existing `CatalogRepository`.
- `CatalogDocuments` (mapping, LIKE-to-regex, locale guard), `MongoCatalogSeed` (reads the JSON),
  `MongoCatalogLoader` (drop, insert, indexes) and `MongoCatalogSeedCallback` (Flyway `afterMigrate`).
- Mongo auto-configuration excluded on `!mongo`.
- Test-side: `MongoTestcontainersCustomizerFactory` + `MongoTestcontainersConfiguration` via `spring.factories`.
- The generator `scripts/make_mongo_seed.py` and the seed `db/mongo/catalog-seed.json`.

**Files touched:**
- Code: `app/pom.xml`, `app/src/main/resources/application.yml`, `application-mongo.yml` (new),
  `app/src/main/resources/db/mongo/catalog-seed.json` (new), and in
  `app/src/main/java/com/example/petstore/catalog/internal/` the new `CatalogDocuments.java`,
  `MongoCatalogLoader.java`, `MongoCatalogRepository.java`, `MongoCatalogSeed.java` and `MongoCatalogSeedCallback.java`.
- Tests (all in `catalog.internal`, all new):
  - `CatalogDocumentsTests`, `MongoCatalogSeedTests`, `MongoCatalogSeedDriftTests`, `MongoDisabledByDefaultTests`,
    `MongoTestcontainersCustomizerTests` and `MongoCatalogSeedCallbackTests`, which run in the default build;
  - `MongoCatalogLoaderTests` and `MongoCatalogRepositoryParityTests`, tagged `mongo`;
  - the test wiring: `MongoTestcontainersCustomizerFactory`, `MongoTestcontainersConfiguration` and
    `app/src/test/resources/META-INF/spring.factories`.
- Scripts: `scripts/make_mongo_seed.py`, `scripts/test_make_mongo_seed.py`.
- Docs: `docs/adr/0024-mongodb-branch-spike.md` (result addendum), `docs/tasks.md`, `docs/evidence/mongo-spike.txt`.

**Not touched:** `contract/**`, `legacy/`, `main`.

**Evidence** (`docs/evidence/mongo-spike.txt`):
- TDD red:
  - the new Java unit tests failed to compile before the classes existed;
  - the Python test failed to import before the generator existed;
  - with a stub repository, the catalog contract tests on `-Pmongo` gave 83 run, 81 failed with
    `UnsupportedOperationException`.
- Green:
  - `./mvnw clean verify -Pmongo`: exit 0, 257 tests, 0 failures (83 catalog contract + 3 loader + 171 parity), 44.6 s;
  - 13 Flyway resets and 17 MongoDB seed loads in that log;
  - `./mvnw clean verify` (default): exit 0, 996 tests (957 before + 39 new), coverage gate met;
  - Python: 62 tests OK, `make_mongo_seed.py --check` exit 0.

**Demo:** `dev,mongo` against a local `mongo:8.0`: started, loaded 5/16/28, and FISH `category.screen` rendered its
products. Every other screen is unchanged and stays relational.

## 2026-12-06 — README: MongoDB spike run steps (branch `spike/mongodb`)
**Input:** owner request: add the Docker steps for `mongo:8.0` to the README on `spike/mongodb`, with a separate option
for the original images. The owner said "local-images"; the profile is `legacy-images` (ADR-0025).

**What changed:** a new README section, "MongoDB catalog (spike branch `spike/mongodb`)". It covers:
- the Docker check;
- `./mvnw verify -Pmongo`;
- starting `mongo:8.0` on localhost only;
- 3a `dev,mongo` and 3b `dev,mongo,legacy-images`;
- checks, stop, and optional authentication through a git-ignored `.env`.

Docs only.

**Files touched:** `README.md`, `docs/plan-of-record.md`.

**Evidence:** a 3b smoke run with the jar against `mongo:8.0` on port 27077, using a separate H2 file because a
running dev app held `app/data/petstore.mv.db`:
- the seed log line `5 categories, 16 products, 28 items`;
- the `legacy-images` log line;
- `main.screen` referenced `splash.gif`, served at 36097 bytes (the legacy file);
- the FISH category page listed FI-FW-02 and FI-SW-01 (legacy page size 2).

3a was smoke-run in T-MONGO-SPIKE.

## 2026-12-06 — Executive summary and evidence: MongoDB spike (branch `spike/mongodb`)
**Input:** owner request: record in the evidence and the executive summary that the MongoDB spike works, on
`spike/mongodb` only.

**What changed:**
- `docs/evidence/mongo-spike.txt`: added the manual 3a and 3b runs. The lines are from the run logs and curl output.
- `docs/executive-summary.md`:
  - a branch note in the header;
  - a new §10 with every number from `mongo-spike.txt`;
  - §8: the stale "the MongoDB spike decides order history" corrected to "excluded" (ADR-0024 addendum).
- §1–9 numbers for the main migration are unchanged.

**Files touched:** `docs/executive-summary.md`, `docs/evidence/mongo-spike.txt`, `docs/plan-of-record.md`.

**Not touched:** `main`. The same stale §8 line remains there, by owner choice.

## 2026-12-07 — MongoDB spike: review fixes (branch `spike/mongodb`)
**Input:** the reviewer agent approved PR #10 with changes, with no blockers. The owner approved fixes 1–4 ("First"),
then the escape-rule fix ("Fix to match H2"), which changes unit tests from the earlier T-MONGO-SPIKE task.

**What changed:**
- `MongoCatalogRepository.search`: no keywords → no rows. Before, MongoDB rejected the empty `$or`.
- `CatalogDocuments.likeToRegex`: a backslash is now literal. Hibernate sends `like ? escape ''`, seen with
  `show-sql` and probed on H2 2.3.232. The old rule assumed H2's default escape `\`.
- Tests:
  - parity cases `[]`, `\`, `a\`, `h\`, `a\eb`, `\e` (red first: 12 errors, 9 failures);
  - the `CatalogDocumentsTests` backslash rows rewritten to the H2 rule.
- Docs:
  - ADR-0024: the review-fixes addendum, and correction notes on the start decisions and finding 3;
  - design-spec §14: the escape rule;
  - README: a warning to use a dedicated MongoDB;
  - evidence: a new "Review fixes" section;
  - executive summary §10: the rerun numbers.

**Files touched:** `app/src/main/java/com/example/petstore/catalog/internal/{CatalogDocuments,MongoCatalogRepository}.java`,
`app/src/test/java/com/example/petstore/catalog/internal/{CatalogDocumentsTests,MongoCatalogRepositoryParityTests}.java`,
`README.md`, `docs/adr/0024-mongodb-branch-spike.md`, `docs/design-spec.md`, `docs/evidence/mongo-spike.txt`,
`docs/executive-summary.md`, `docs/plan-of-record.md`.

**Test evidence:**
- `./mvnw clean verify -Pmongo`: 329 tests, 0 failures, 44.1 s, with 243 parity cases.
- `./mvnw clean verify`: 997 tests, coverage gate met.

**Not done:** the reviewer's nits, by owner choice. The data-only extension follows as its own entry.

## 2026-12-07 — T-MONGO-EXT start: account data and the order-ID counter on MongoDB (branch `spike/mongodb`)
**Input:** the owner asked to extend the spike to the other tables as collections.

**Owner decisions:**
- data only: `signon_user`, `customer` and `order_id_seq` move, and the event registry stays on JPA/H2;
- FR-39 is kept with MongoDB transactions, which need a replica set;
- `-Pmongo` runs the contract tests of every slice.

**Correction:** while asking about scope, I described the data-only option as needing no replica set. Sign-up writes
two documents, so FR-39 does need one. The owner chose transactions once this was explained.

**What changed (decisions only, before code):**
- the ADR-0024 addendum "extension to the account data and the order-ID counter";
- design-spec §14.1;
- technology guide: MongoDB entry and transactions;
- requirements OOS-15;
- tasks.md: a new T-MONGO-EXT entry.

**Files touched:** `docs/adr/0024-mongodb-branch-spike.md`, `docs/design-spec.md`, `docs/technology-guide.md`,
`docs/requirements.md`, `docs/tasks.md`, `docs/plan-of-record.md`.

## 2026-12-07 — T-MONGO-EXT done: account data and the order-ID counter on MongoDB (branch `spike/mongodb`)
**What changed:**
- `-Pmongo` runs every slice's contract tests. Baseline green on the old stores: 577 tests.
- Red step: throwing stubs. 140 of 577 failed, all in `signon`, `customer` and `order`.
- `shared`:
  - `AccountTransactions.MANAGER`;
  - `AccountTransactionAlias` (`!mongo`: an alias of the JPA `transactionManager`);
  - `MongoTransactionsConfig` (`mongo`: `MongoTransactionManager` plus the JPA manager as `@Primary`).
- `signon`: `MongoSignonUsers`, `MongoSignonSeed` and `MongoSignonSeedCallback`. `DefaultUserRegistration` uses the
  account manager.
- `customer`:
  - the new `CustomerStore` interface, with `JpaCustomerStore` as the default;
  - `CustomerRecord`, with `CustomerEntity.toRecord`/`fromRecord`;
  - `CustomerDocuments`, `MongoCustomerStore`, `MongoCustomerSeed` and `MongoCustomerSeedCallback`;
  - `DefaultCustomerService` uses `CustomerStore`, saves explicitly, and uses the account manager.
- `order`: `MongoOrderIdAllocator` (driver `findOneAndUpdate`, outside Spring transactions) and
  `MongoOrderCounterCallback`.
- Tests:
  - 19 default-build unit tests: record, documents, callbacks, allocator failure, alias;
  - 19 `mongo` tests: stores, FR-39 atomicity, counter rollback and concurrency, transaction wiring.
- README: a replica-set `docker run` + `rs.initiate`, the account data, and a note on authentication.
- Docs: the ADR-0024 result addendum (findings 8–12), evidence, executive summary §10, and tasks.md ticked.

**Test evidence:**
- `./mvnw clean verify -Pmongo`: 596 tests, 0 failures, 2 min 14 s.
- `./mvnw clean verify`: 1016 tests, coverage met.
- A manual run against a replica set (port 27078, app on 8099 because 8080 was in use): sign-up and sign-on worked,
  and the card is stored encrypted.

**Not done:** the event registry (owner decision). Field-length validation is recorded as finding 10, not changed.

## 2026-12-07 — MongoDB spike: second review of T-MONGO-EXT (branch `spike/mongodb`)
**Why:** the owner asked for another reviewer run. Verdict: approve with changes, no blockers. The owner chose:
fix the counter type and the test-scope wording, document the data loss on stop, and record the concurrent sign-up
case as a known gap.

**What changed:**
- `MongoOrderIdAllocator` reads the counter as any whole number (Int32, Int64, whole double). Anything else is
  `OrderIdAllocationException`, not a raw `ClassCastException`. New `MongoOrderIdAllocatorStoredValueTests` (5,
  default build), written first and seen failing (4 of 5) before the fix.
- Wording: `-Pmongo` runs the six slices' contract tests but not the two `e2e` browser journeys (`skipITs`). Fixed in
  `tasks.md` (acceptance 5 and status), `design-spec.md` §14.1, `executive-summary.md` §10, ADR-0024 and `README.md`.
- `README.md`: stopping the `--rm` container deletes accounts and the counter, so order IDs restart and repeat; a
  named volume keeps them.
- ADR-0024: a "second review" addendum with the fixes and known gaps 13–15 (concurrent sign-up write conflict,
  leftover H2 account data, read transactions). One reviewer finding, an H2 order-table key collision, was wrong:
  there is no order table.

**Files:** `app/src/main/java/com/example/petstore/order/internal/MongoOrderIdAllocator.java`,
`app/src/test/java/com/example/petstore/order/internal/MongoOrderIdAllocatorStoredValueTests.java`, `README.md`,
`docs/adr/0024-mongodb-branch-spike.md`, `docs/design-spec.md`, `docs/executive-summary.md`, `docs/tasks.md`.

**Test evidence:**
- `./mvnw clean verify`: 1021 tests (1016 + 5 new), 0 failures, coverage met.
- `./mvnw clean verify -Pmongo`: 596 tests, 0 failures, 2 min 18 s, including `MongoOrderIdAllocatorTests` (5).
  The new test class is untagged, so it runs in the default build, not in `-Pmongo`.

## 2026-12-07 — T-MONGO-NOH2 start: an H2-free `mongo` profile (branch `spike/mongodb`)
**Input:** the owner said keeping H2 for the spike seemed silly and asked to remove it.

**Owner decisions:** only the `mongo` profile goes H2-free (the default build stays H2); the event registry moves to
MongoDB with `spring-modulith-starter-mongodb` (a new dependency); a test-only `Flyway` adapter keeps the locked
`FlywayResetExtension` working; `MongoCatalogRepositoryParityTests` is retired.

**What changed (decisions only, before code):** the ADR-0024 addendum "an H2-free `mongo` profile", design-spec
§14.1, the technology guide (MongoDB entry and table row), requirements OOS-15, and a new T-MONGO-NOH2 entry in
tasks.md.

**Files touched:** `docs/adr/0024-mongodb-branch-spike.md`, `docs/design-spec.md`, `docs/technology-guide.md`,
`docs/requirements.md`, `docs/tasks.md`, `docs/plan-of-record.md`.

## 2026-12-07 — T-MONGO-NOH2 done: an H2-free `mongo` profile (branch `spike/mongodb`)
**What changed:**
- `pom.xml`: `spring-modulith-starter-mongodb` (Modulith BOM), approved by the owner.
- `application-mongo.yml`: excludes the DataSource, JPA, JPA repository, Flyway, H2 console and Modulith JPA event
  auto-configurations; Spring Data MongoDB repositories off. `application.yml` (`!mongo`): excludes the Modulith
  MongoDB event and transaction auto-configurations.
- `shared`: `MongoTransactionsConfig` deleted (Modulith provides the `MongoTransactionManager`); `AccountTransactionAlias`
  now in every profile; new `MongoDemoDataRunner` (`mongo & dev`) and `MongoEventPublicationResetCallback`
  (`mongo & test`).
- `!mongo` on `JdbcSignonUsers`, `JpaCustomerStore`, `SequenceOrderIdAllocator`, and `(dev | test) & !mongo` on the
  `V30_1`/`V40_1` demo migrations.
- Tests: the test-only `MongoFlywayAdapterConfig` (a `Flyway` with no DataSource for the locked reset);
  `MongoWithoutH2Tests` (3, `mongo`); `MongoTransactionsConfigTests` rewritten for one manager (approved);
  `MongoDemoDataRunnerTests` (2), `MongoEventPublicationResetCallbackTests` (3), `MongoFlywayAdapterConfigTests` (3);
  `MongoCatalogRepositoryParityTests` deleted (owner decision). No contract test touched.
- Docs: ADR-0024 result addendum (findings 16–17), README, executive summary §10, evidence, tasks.md ticked.

**Test evidence:**
- Red: `-Pmongo` 599 tests, 4 failures (the new and rewritten assertions) before the code.
- `./mvnw clean verify -Pmongo`: 356 tests, 0 failures, 2 min 08 s; no relational log line; 49 resets; 331 contract
  tests.
- `./mvnw clean verify`: 1029 tests, 0 failures, coverage met.
- Manual `dev,mongo` run (port 27079, app on 8099): seeds loaded once; orders `10011` and `10012` across a restart;
  both publications completed in MongoDB; no `data/` directory.

**Decisions:** recorded in the ADR-0024 addendum "an H2-free `mongo` profile" before the code.

## 2026-12-07 — T-MONGO-NOH2 review fixes (branch `spike/mongodb`)
**Why:** the reviewer agent approved with changes; the owner said to take the recommendations.

**What changed:**
- `MongoDemoDataRunner` is a `SmartInitializingSingleton` instead of an `ApplicationRunner`, so dev seeding finishes
  before Tomcat starts. Its unit tests (this task) call `afterSingletonsInstantiated()`; red (compile) before the change.
- New `MongoOrderEventTransactionTests` (2, `mongo`): a rolled-back checkout transaction leaves no `OrderPlaced`
  publication; a committed one stores one that completes. It checks Modulith behaviour and passed on its first run;
  I did not see it fail.
- `MongoEventPublicationResetCallback`: comment no longer claims indexes.
- Docs: the README replica-set note (the app does not start on a standalone MongoDB), the authentication section (no
  standalone route), a "Not covered: `prod,mongo`" section; design-spec §14.1; ADR-0024 review addendum (finding 9
  corrected, gaps 18–20); executive summary; tasks.md.

**Correction:** finding 9 and the README said a standalone MongoDB still served the catalog and sign-on. After
T-MONGO-NOH2 that was wrong; a manual run showed the app fails at startup on a standalone MongoDB.

**Test evidence:**
- `./mvnw clean verify -Pmongo`: 358 tests, 0 failures, 1 min 59 s; no relational log line; 50 resets.
- `./mvnw clean verify`: 1029 tests, 0 failures, coverage met.
- Manual: standalone `mongo:8.0` → startup fails in Modulith's resubmission lookup; replica set → seeds logged
  before "Tomcat started", catalog page 200.

## 2026-12-07 — T-DEFAULT-PROFILE start: run as `dev` when no profile is set (branch `fix/default-dev-profile`)
**Input:** the owner was concerned that someone trying the code with no profile would get no data and think it broken.
A run with no profile failed at startup ("Could not resolve placeholder 'PETSTORE_CARD_KEY'"); with the key set it
would start with an empty catalog, because demo data is `dev`/`test` only (ADR-0005).

**Owner decisions:** default to `dev` with a startup warning; make the change on `main` through this branch, then
merge `main` into `spike/mongodb`.

**What changed (decisions only, before code):** ADR-0028 and its index row, design-spec §11, the technology guide
Configuration row, and a new T-DEFAULT-PROFILE entry in tasks.md.

**Files touched:** `docs/adr/0028-default-profile-dev.md`, `docs/adr/README.md`, `docs/design-spec.md`,
`docs/technology-guide.md`, `docs/tasks.md`, `docs/plan-of-record.md`.

## 2026-12-07 — T-DEFAULT-PROFILE done: run as `dev` when no profile is set (branch `fix/default-dev-profile`)
**What changed:**
- `application.yml`: `spring.profiles.default: dev` (ADR-0028).
- New `shared.internal.DemoProfileWarning`: one WARN line at startup when the default `dev` is in use.
- README: the Quick start runs `./mvnw spring-boot:run` and `java -jar …` with no profile; the profile list says `dev`
  is the default and `prod` must be explicit.
- Tests (new): `DemoProfileWarningTests` (4) and `DefaultProfileTests` (2). `DefaultProfileTests` failed first (the
  default profile was `default`); the warning tests failed to compile before the class existed. No contract test
  changed.

**Files:** `app/src/main/resources/application.yml`,
`app/src/main/java/com/example/petstore/shared/internal/DemoProfileWarning.java`,
`app/src/test/java/com/example/petstore/shared/internal/DemoProfileWarningTests.java`,
`app/src/test/java/com/example/petstore/shared/internal/DefaultProfileTests.java`, `README.md`, `docs/tasks.md`,
`docs/plan-of-record.md`.

**Test evidence:**
- `./mvnw clean verify`: 962 tests, 0 failures, coverage met.
- Manual, jar with no profile and no environment variables, from an empty directory: `falling back to 1 default
  profile: "dev"`, the DemoProfileWarning WARN line, `category.screen?category_id=FISH` 200 with the fish products,
  sign-on `j2ee` 302 to `main.screen`, and `./data/` created.
- Manual, jar with `prod` and no environment variables: startup failed (`'url' must start with "jdbc"`), with no
  warning and no fallback to `dev`.

## 2026-12-07 — Merge `main` (T-DEFAULT-PROFILE, PR #11) into `spike/mongodb`
**What changed:** `main` merged into the spike branch with a merge commit (no rebase). Conflicts were in
`docs/tasks.md` and this file only, where both branches had added entries; both sides were kept. The spike README
now says to always include `dev`, because `mongo` on its own switches off the no-profile `dev` default (ADR-0028).

**Test evidence:**
- `./mvnw clean verify`: 1035 tests (1029 + 6 from T-DEFAULT-PROFILE), 0 failures, coverage met.
- `./mvnw clean verify -Pmongo`: 358 tests, 0 failures (the new tests are untagged, so they run in the default build).
