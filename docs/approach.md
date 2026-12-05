# Approach — Pet Store 1.3.1_02 petstore → Java 21 / Spring Boot / Spring Modulith

## Goal
Migrate the petstore application to Java 21, Spring Boot and Spring Modulith, built with Maven and runnable with
`./mvnw spring-boot:run`, with no app server. The legacy vertical slices (catalog, sign-on, account, cart, checkout)
and their observable behavior are preserved. Where an audit finding was fixed on purpose, the new behavior is an
approved deviation with an ADR and a test.

## Strategy
- **Rewrite underneath, keep the surface.** The legacy URLs (`*.screen`, `*.do`, under `/petstore`), the screen
  flow, the visible text per locale and the seed data stay. EJB, WAF, JSP, JNDI and JMS are replaced, not ported
  (ADR-0001, ADR-0003, ADR-0027).
- **Static derivation.** The legacy app was never run. Expected behavior comes from the source, the descriptors, the
  seed data and the DTDs, cited in `requirements.md`. Where the legacy outcome was unconfirmable, an ADR decided it.
- **Parity vs deviation.** Each FR is either parity (matches legacy) or a deviation that names one ADR. Fixes with
  nothing observable are NFRs (ADR-0022 addendum). The equivalence matrix is generated from real test results.
- **Vertical slices as Modulith modules:** `catalog`, `signon`, `customer`, `cart`, `order`, plus `shared`
  (ADR-0002). Each slice owns its controllers, templates, REST endpoints and migrations.

## Phases
| Phase | Output | Gate |
|---|---|---|
| 3. Design (this phase) | `requirements.md`, `design-spec.md`, `tasks.md`, technology guide | Owner review |
| 4. Scaffold | Buildable empty app, modules, profiles, quality gates, contract-surface types (`T-SCAFFOLD`) | `verify` green |
| 4b. Tooling and inputs | Equivalence script with tags (`T-TOOLING`), message bundles (`T-BUNDLES`), image prompts (`T-IMG-*`) | `verify` green; owner checks the images |
| 5. Contract suite | Locked contract tests for every FR (`T-CT-*`), expected to fail | Reviewer, then owner commits "test: approved contract suite" |
| 6. Slices | `T-SHARED` → `T-CATALOG` → `T-CART` → `T-SIGNON` → `T-CUSTOMER` → `T-ORDER` | Per task: its slice leaves `contract.pending`, its tests pass, `verify` green, reviewer |
| 7. Harden and present | CI, README, evidence, executive summary (`T-CI`, `T-README`, `T-EVIDENCE`) | `contract.pending` empty; generated reports |
| Optional | MongoDB catalog spike on a branch (`T-MONGO-SPIKE`) | Addendum to ADR-0024 |

**Slice order.**
1. `shared` first: locale, errors and layout are used by every screen.
2. `catalog`: everything else reads it.
3. `cart` right after `catalog`, so anonymous browse-and-shop is demoable early.
4. `signon` before `customer`: sign-up step 2 builds on step 1.
5. `order` needs `cart` and `customer`.

A contract test is tagged with the latest slice it needs (`design-spec.md` §13), so a slice never inherits tests for
behavior a later slice builds. Each slice task lists its known dead links.

**Keeping the build green with a locked, failing suite** (ADR-0022 addendum). Every contract test class carries a
slice tag. The pom property `contract.pending` excludes the tags of slices not yet built. A slice task removes its
own tag, so its tests must pass in that task. Contract tests are never edited or disabled; CI fails while the list is
not empty.

## Working rules (from CLAUDE.md)
- Per task: run the task's contract tests and see them fail → write failing unit tests → implement →
  `./mvnw verify` green → tick `tasks.md` → append to `plan-of-record.md`.
- Determinism: an injected `Clock`, fixed test beans, Flyway reset per test class, random test order.
- Anything not covered by these docs is a "never assume" stop: options, owner decision, ADR, plan of record.

## Scope
- **In scope:** the petstore web app: browse, search, locale, sign-on/off, sign-up, account, cart, checkout, and the
  order hand-off as an event plus PurchaseOrder 1.1 XML; a thin `/api/v1`; the CI build.
- **Out of scope:** see `requirements.md` §9 (OPC, supplier, admin, lockout, TLS, caching, real broker, order
  persistence, CodeQL/Dependabot/SonarCloud, translations, NFRs the legacy app lacks, the runtime comparison).

## Risks
| Risk | Mitigation |
|---|---|
| Static derivation misses runtime-only legacy behavior | Unconfirmed points are ADR decisions marked deviation; follow-up OOS-14 |
| Message-bundle extraction drifts from the JSP text | Mechanical extraction task with a per-locale review; FR-19 contract tests read the legacy text tables |
| Currency symbols differ between JDK 1.4 and Java 21 | Tests assert amount and currency code only (ADR-0017 addendum) |
| The locked suite cannot compile before the slices exist | The scaffold creates the contract-surface types (design-spec §13) |
| Legacy images cannot be redistributed | Owner-generated same-subject images (ADR-0025) |
