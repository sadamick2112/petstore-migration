# CLAUDE.md — Pet Store Modernization

## Mission
Migrate the Sun/Oracle Java Pet Store 1.3.1_02 **petstore** application (J2EE 1.3, EJB 2.x, JSP/WAF, JMS, Ant)
to **Java 21 + Spring Boot (latest stable) + Spring Modulith**, built with Maven, runnable locally with no app server.
Preserve the legacy vertical slices and observable behavior. Modernize the implementation underneath them.

## Repository layout
- `legacy/` — original source. **READ-ONLY. Never modify, move, reformat, or delete anything here.**
- `app/` — the migrated Spring Boot application (Maven).
- `docs/` — source of truth for this migration:
  - `discovery/` — inventory and audit of the legacy code (facts only, each with file references). 
  - `discovery/audit.md` lists findings (AUD-n) with a disposition: Fix in migration / Preserve / Follow-up
  - `approach.md` — strategy, phases, scope, and what is out of scope
  - `requirements.md` — functional (FR-x) and non-functional (NFR-x) requirements, each traced to legacy evidence
  - `design-spec.md` — modules, flows, API contracts, events/messaging, data model, design choices
  - `technology-guide.md` — every legacy and modern technology, how it's used, and what replaces what.
    Keep each entry's status (Decided / Proposed / Optional / Out of scope) in step with the ADRs.
    A technology not in this guide or the design spec is a "never assume" stop.
  - `tasks.md` — migration checklist (the only place task status lives)
  - `plan-of-record.md` — append-only log of what changed, when, and why
  - `adr/NNNN-title.md` — Architectural Decision Records

## Prime directive: never assume
If something is not covered by `docs/` (or the docs conflict with the code or with each other):
1. **Stop.** Do not write code or docs based on a guess.
2. Explain the gap in 2–4 sentences, citing the files involved.
3. Propose 1–3 options with trade-offs and a recommendation.
4. Wait for my answer.
5. After approval: update the affected docs, write an ADR if it is a design decision,
   and add an entry to `plan-of-record.md`. Only then continue.

"Unclear" includes: legacy behavior you can't confirm from source, a missing API detail, a library/version choice
not already in the design, any change to scope, and any deviation from a task's acceptance criteria.

## Test integrity (non-negotiable)
There are two kinds of tests, with different rules.

**1. Contract and acceptance tests: locked.**
- Derived from the legacy app (seed data, screen flows, sign-on rules, order XML schema) and traced to FR IDs.
- Live in a `contract` package/folder: `app/src/test/java/com/example/petstore/contract/**` and
  `app/src/test/resources/contract/**`. Each test puts its FR ID in its display name,
  e.g. `@DisplayName("[FR-03] adds an item to the cart")`. The equivalence report is generated from this.
- Requirements in `docs/requirements.md` use this table format, which `scripts/equivalence_matrix.py` parses:
  `| FR-03 | Behavior | Legacy evidence (file paths) | Contract / Design review / Not verified |`. 
  An intentional difference from legacy (an audit fix) uses the level Contract (deviation: ADR-nnnn).
- Written only in the approved test-authoring step, reviewed and committed by the human.
- A hook blocks any edit to them unless the human unlocks it. **Never modify, delete, disable, or weaken them.**
  If one seems wrong, stop and explain why with evidence from the legacy code. I decide.

**2. Unit tests: written by you, in every slice.**
- Derived from the design spec. Live next to the code they test (same package, outside `contract`).
- Write them test-first: a failing unit test, then production code to make it pass.
- You may create new unit tests and change unit tests you wrote **in the current task**.
- Do not change unit tests from earlier tasks without asking first.

**Rules for both kinds:**
- Never make a test pass by weakening it: no `@Disabled`, no loosened assertions, no catch-and-ignore,
  no editing expected values to match wrong output. Fix the production code.
- Do not put contract-style tests (legacy-parity behavior) outside the `contract` folder to avoid the lock.
- TDD order in each task: run the task's contract tests (failing) → write failing unit tests → implement → all green.
- Every task ends with `./mvnw -q verify` green (from `app/`). Report the result honestly, including failures.

## Determinism rules (tests and code)
- No `LocalDateTime.now()`, `new Date()`, `System.currentTimeMillis()` in production code: inject a `java.time.Clock`.
  Tests use a fixed clock.
- No unseeded randomness. IDs come from a database sequence, not UUIDs or timestamps, unless an ADR says otherwise.
- Money is `BigDecimal` with an explicit scale and rounding mode (per the design spec).
- Tests must not depend on execution order, on each other, on the machine's timezone/locale, or on external services.
  Each test class gets a known database state (seed data, reset between classes).
- Never claim a result you did not see. Numbers in the executive summary come only from generated reports.

## Engineering rules
- Java 21. Use records, sealed types, pattern matching, and text blocks where they improve clarity. No preview features.
- Coding standard: **Google Java Style** via Spotless + google-java-format. Run `./mvnw spotless:apply` before finishing.
- Spring Modulith: one top-level package per module under `com.example.petstore`. Modules talk via their public API
  or via application events, never through another module's `internal` package. `ModularityTests` must pass.
- Constructor injection only, in production code and tests alike (test classes take their beans through the
  constructor; `spring.test.constructor.autowire.mode=all` is set). No field injection. No static mutable state.
- Persistence lives behind repository interfaces owned by the module, so the relational → MongoDB swap is contained.
- Configuration goes in `application.yml` with profiles. **No secrets in the repo, ever** — no passwords, tokens,
  keys, or real credentials in code, config, tests, docs, or commit messages. Use environment variables or a git-ignored
  `.env`. Seed users and demo data are fine if clearly labeled as demo values.
- Add dependencies only if the design spec names them. Anything else is a "never assume" stop.
- Keep changes scoped to the current task. No drive-by refactors.

## Working a task (implementation sessions)
1. Read `docs/approach.md`, `docs/design-spec.md`, and the task's entry in `docs/tasks.md`.
2. Restate the task's acceptance criteria and the tests that prove them. Ask if anything is ambiguous.
3. Run the task's contract tests and confirm they fail for the expected reason.
4. Implement in small steps, test-first: write a failing unit test, make it pass, repeat. Run tests often.
5. Done = acceptance criteria met + task's contract tests green + new unit tests for the new code
   + `./mvnw verify` green + checklist ticked in `tasks.md` + entry in `plan-of-record.md`
   (what changed, files touched, test evidence, any decisions/ADRs).

## Commands
- Build and test: `cd app && ./mvnw verify`
- Run: `cd app && ./mvnw spring-boot:run`
- Format: `cd app && ./mvnw spotless:apply`

## Git
- Small commits, conventional-commit style (`feat(catalog): ...`, `test(cart): ...`, `docs(adr): ...`).
- Never push, force-push, or rewrite history. I push.
