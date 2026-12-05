# Migration Playbook — prompts per phase

Model key: **[Opus]** = reasoning-heavy (discovery, design, review). **[Sonnet]** = implementation.
Start each phase in **plan mode** and approve the plan before Claude writes anything.

---

## Phase 1 — Discovery and audit  [Opus, ~25 min]
Two parts that run together: an **inventory** (what the legacy app does) and an **audit** (how well it does it,
measured against modern standards). The inventory defines the behavior to preserve; the audit decides what to
deliberately fix, preserve, or defer.

> First confirm the exact Pet Store version from the source (readme, build files, deployment descriptors) and how
> petstore sends orders to OPC (JMS, web service, or both). If the version isn't 1.3.1_02, stop and tell me.
>
> Then use general-purpose subagents running in parallel. Each subagent only reads and returns its findings to you;
> you write all files in `docs/discovery/` yourself.
>
> **Inventory subagents**, one per legacy component under `legacy/` (catalog, customer, signon, cart, purchaseorder,
> uidgen, asyncsender, servicelocator, xmldocuments, waf, petstore web app). For each, record in
> `docs/discovery/<component>.md`: responsibility, EJBs/DAOs/servlets/JSPs, deployment descriptors, tables and SQL,
> messaging destinations and message formats (DTDs/XML), screens and request mappings, and dependencies on other
> components. Facts only, each with a file reference.
>
> **Audit subagents**, one per area, each covering the petstore app only:
> 1. *Security:* authentication flow and session handling; password storage; which screens are protected and how
>    (authorization); sensitive data stored or displayed (credit card numbers, personal data) and whether it's masked or
>    encrypted; SQL built by string concatenation (injection risk); JSP output escaping (XSS); CSRF protection; HTTPS/SSL
>    requirements in descriptors; credentials or secrets in config files and descriptors; sensitive data in logs; error
>    pages that expose stack traces.
> 2. *Data integrity and concurrency:* transaction boundaries and attributes; what happens on partial failure during
>    checkout; inventory updates under concurrent orders; ID generation under concurrency; validation of user input.
> 3. *Operability:* logging, error handling, configuration, caching, performance patterns (e.g. fast-lane reader),
>    internationalization, and anything relying on app-server features.
> 4. *Code health:* dead or unused code, deprecated/removed APIs, end-of-life dependencies, absence of tests.
>
> Write `docs/discovery/audit.md` as a table: ID (AUD-n) | area | finding | evidence (file:line) | risk (high/medium/low)
> | proposed disposition: **Fix in migration** (state the fix) / **Preserve** (behavior must match legacy) /
> **Follow-up** (out of scope). Do not decide dispositions; propose them for the interview.
>
> Finally write `docs/discovery/inventory.md`: confirmed version, component map, user-facing flows (browse, search,
> sign in/up, cart, checkout, account), data model, out-of-process integrations, and a list of **open questions**.
> Do not propose a design yet.

## Phase 2 — Interview and decisions  [Opus, ~15 min]
> Read `docs/discovery/`. Interview me using the AskUserQuestion tool: one topic at a time, 2–4 options each, your
> recommendation first. Cover: UI approach, module boundaries, persistence and DB, messaging replacement for the
> petstore→OPC hand-off, security for the legacy sign-on, coding standard, test strategy, CI/CD scope, MongoDB
> stretch-goal approach, placeholder images (legacy images can't be redistributed), anything in the open-questions list, and the disposition of every **high and medium**
> audit finding (low findings: propose dispositions in one batch question). Record each answer as an ADR in
> `docs/adr/` (context, options, decision, consequences), update the disposition column in `audit.md`, and log it in
> `docs/plan-of-record.md`.
> Group the remaining audit findings by theme; list only high-risk ones individually.
> Use docs/discovery/ as the source; open legacy files only to check a specific citation.
> Tag contract tests parity or deviation; record that in the test strategy ADR.

**Note on fixes vs. equivalence:** a "Fix in migration" finding (e.g. hashing passwords, masking card numbers,
parameterized queries) means the new app *intentionally* differs from the legacy app. Each one needs an ADR, and its
requirement says so, so the equivalence report shows it as a deliberate, tested deviation rather than a mismatch.

## Phase 3 — Approach, requirements, design, tasks  [Opus, ~20 min]
> From the discovery docs, audit, and ADRs, write `docs/approach.md`, `docs/requirements.md` (FR/NFR with IDs, each
> traced to legacy evidence; for each audit finding marked "Fix in migration", add or amend a requirement that states
> the fixed behavior, cites the AUD and ADR IDs, and use verification level `Contract (deviation: ADR-nnnn)`; turn
> "Follow-up" findings and NFRs the legacy app doesn't have into an OUT OF SCOPE / follow-up list), `docs/design-spec.md`
> (module map, Mermaid flow diagrams per slice, OpenAPI-style contracts, event catalog, data model, MongoDB mapping
> section, design-choices table linking to ADRs), update `docs/technology-guide.md` (correct anything discovery
> disproved, remove "confirm in discovery" notes, set each status and link its ADR), and `docs/tasks.md` (ordered checklist; each task has ID, goal,
> inputs, acceptance criteria, the tests that prove it, and dependencies). Keep each doc lean. Stop for my review.

## Phase 4 — Scaffold  [Sonnet, ~15 min]
> Do task T-SCAFFOLD from `docs/tasks.md`.

## Phase 5 — Contract tests first  [Sonnet writes, Opus reviews; human unlocks tests, ~15 min]
Run `touch .claude/TESTS_UNLOCKED` first.
> Do the contract-test tasks in `docs/tasks.md`: write contract and acceptance tests for every FR, derived only from
> the approved requirements, design spec, and legacy evidence (seed data, screen flows, sign-on rules, order XML schema).
> Put them under `app/src/test/java/com/example/petstore/contract/` (and `src/test/resources/contract/` for fixtures).
> Name the FR ID each test proves. Do not write production code or unit tests. The tests are expected to fail.
> Finish with a table mapping every FR ID to its tests, and list any FR with no test.

Then, in a fresh session:
> Use the reviewer subagent to review the uncommitted contract tests against requirements.md and docs/discovery/.
> Focus on FRs with no test, assertions not backed by legacy evidence, and weak or tautological assertions.

Fix what the review finds (tests still unlocked), commit as `test: approved contract suite`,
then run `rm .claude/TESTS_UNLOCKED`.

## Phase 6 — Slice implementation  [Sonnet, one fresh session per task]
> Do task <ID> from `docs/tasks.md`. Follow CLAUDE.md "Working a task": run the task's contract tests first,
> then work test-first with new unit tests next to the code.

Before accepting each task, check that the contract tests were not changed (should print nothing):
```bash
git diff --stat HEAD -- '**/src/test/**/contract/**'
```

Between slices, in a fresh session:
> Use the reviewer subagent to review task <ID>.

The reviewer (`.claude/agents/reviewer.md`) runs on Opus with no edit tools and works through a fixed checklist:
legacy parity, test integrity, unit test coverage, design conformance, determinism, security, code quality, and
docs/traceability. It returns a verdict and a findings table.
- **REQUEST CHANGES:** paste the blocker and should-fix findings back into the implementation session (or a new
  Sonnet session) as "Fix these review findings for task <ID>". Then run the reviewer again.
- **Questions for the human:** answer them yourself; if one changes the design, follow the change-control protocol.
- You still approve the merge. The reviewer is a second opinion, not a sign-off.

Near the end, also run the built-in security review on the whole change set.

## Phase 7 — Harden and present  [Sonnet, then Opus]
> Write the README (prerequisites, build, run, test, demo walkthrough, links to the docs, and a "Legacy source" note:
> where the original comes from, that it is not redistributed here because of its license, and how to place it in
> `legacy/` to run the discovery and checksum checks), then do the CI tasks.
> Add a CI step that runs `scripts/equivalence_matrix.py` after the tests and uploads `docs/equivalence-matrix.md`.

Generate the evidence yourself (so the numbers are real):
```bash
scripts/repeat-verify.sh 5                 # determinism: 5 runs, random order, must be identical
python3 scripts/equivalence_matrix.py      # writes docs/equivalence-matrix.md from the JUnit reports
git diff <approval-commit> --stat -- '**/src/test/**/contract/**'   # must print nothing
```

Then [Opus]:
> Fill in `docs/executive-summary.md` from `docs/templates/executive-summary.md`. Take every number from
> `docs/equivalence-matrix.md`, the repeat-verify output I paste below, the JaCoCo report, and the ADRs; cite the
> source for each. Do not estimate or round up. Where evidence is missing, write "not measured".
> <paste repeat-verify output>

Present the executive summary first in the review; the matrix, ADRs, and plan of record are the backup slides.

## Change control (any phase)
> Run the "never assume" protocol: propose options, wait, then update docs + ADR + plan-of-record.
