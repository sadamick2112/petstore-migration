# Migration Playbook — prompts per phase

Model key: **[Opus]** = reasoning-heavy (discovery, design). **[Sonnet]** = implementation and reviews.
Start each phase or task in **plan mode** and approve the plan before Claude writes anything.

**Source of truth for tasks:** from Phase 4 on, `docs/tasks.md` defines the tasks, their order, acceptance criteria
and dependencies. This playbook gives the prompts and the human steps around them. If the two disagree, `tasks.md`
wins; fix the playbook.

## Working rhythm (every task from Phase 4 on)
1. **Branch** from an up-to-date `main`: `git switch main && git pull && git switch -c <branch>`.
2. **New conversation** per task (Sonnet), plan mode; approve in **Auto** mode (guardrails still apply).
3. **Before merging:**
   ```bash
   cd app && ./mvnw -q verify && cd ..                                    # until T-CI exists, this is the gate
   scripts/check-legacy.sh                                                # legacy unchanged
   git diff --stat contract-suite-approved -- '**/src/test/**/contract/**'  # after Phase 5: must print nothing
   git diff main -- app/pom.xml | grep -A3 pending                        # contract.pending only shrank
   ```
4. **Publish** (you, never Claude): `git push -u origin HEAD && gh pr create --fill`, then
   `gh pr merge --squash --delete-branch && git switch main && git pull`.
5. **Tag** milestones on `main` after the merge (phase tags, `contract-suite-approved`, `slice-<name>`).
6. **Check `/usage`** at each task boundary. If a session is past ~85%, stop at a clean point (green, committed).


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

## Phase 4 — Scaffold and setup tasks  [Sonnet]
Tasks (see `docs/tasks.md`): **T-SCAFFOLD** → **T-TOOLING** + **T-BUNDLES** (+ **T-IMG-PROMPTS** any time;
**T-IMG-CHECK** after you add the generated images). One session per task.

> Do task \<ID\> from `docs/tasks.md`. Follow CLAUDE.md "Working a task".

Task notes:
- **T-TOOLING:** tests stay **locked** (its tag meta-test is a unit test outside `contract`).
- **T-BUNDLES:** acceptance item 3 writes the per-locale text table under `app/src/test/resources/contract/text/`,
  so **unlock** for this task only (`touch .claude/TESTS_UNLOCKED`), and lock again after (`rm …`). Add to the prompt:
  > Work one screen at a time; read only the JSPs and screen definitions for that screen. Don't load whole directories.

  Ported legacy text is covered by the license decision in the ADRs (section 1(b): modify/redistribute as part of
  the Program; no images). If no ADR says so yet, add an addendum before porting.
- **T-IMG-PROMPTS / T-IMG-CHECK:** generating the images is an owner action between the two.

Branches: `task/T-SCAFFOLD` (done), `task/T-TOOLING-BUNDLES`, `task/T-IMG`. Tag `main` with `phase-4-scaffold` after
T-SCAFFOLD (done) and `phase-4-setup` after T-TOOLING + T-BUNDLES.

## Phase 5 — Contract tests  [Sonnet writes, Sonnet reviewer, human approves and locks]
Tasks: **T-CT-BASE** → **T-CT-SHARED, -CATALOG, -CART, -SIGNON, -CUSTOMER, -ORDER** → **T-CT-APPROVE**.
All on one branch, one session per task:
```bash
git switch main && git pull && git switch -c test/contract-suite
touch .claude/TESTS_UNLOCKED
```

Prompt for each T-CT task:
> Do task \<T-CT-…\> from `docs/tasks.md`. Additionally:
> - Each test's `@DisplayName` starts with its FR ID, e.g. `[FR-03] …`; deviation tests carry their ADR as tasks.md
>   and T-TOOLING define.
> - Tag every test class with its slice tag and with `parity` or `deviation`.
> - Write the tests **black-box** over HTTP (MockMvc / web test client) against the contract-surface types only.
>   Do not import production classes that don't exist yet: excluded tests must still compile.
> - Expected values come from the legacy evidence cited in the requirements; cite the source in a comment. Never
>   compute an expected value with the code under test.
> - Read only the requirement rows and discovery sections you need for this slice, not whole files.
> - With every slice still in `contract.pending`, `./mvnw verify` must be green. Show me that run.
> - Finish with the FR → test table and list any FR you could not test, with the reason.

**T-CT-APPROVE** (the most important human step in the project):
1. Reviewer, in a fresh session:
   > Use the reviewer subagent to review the uncommitted contract tests against `requirements.md`, the ADRs and
   > `docs/discovery/`. Focus on FRs with no test, assertions not backed by legacy evidence, weak or tautological
   > assertions, missing FR IDs or tags, and imports of production classes.
2. Your own sample check against `docs/reviews/contract-test-review.md` (about 10 FRs whose expected values you
   looked up yourself in the legacy source).
3. Fix the findings while still unlocked. Decide any scope cuts now (e.g. ja/zh locale tests, Playwright journeys)
   so the locked suite matches what will be built.
4. Lock and publish:
   ```bash
   git add app/src/test docs && git commit -m "test: approved contract suite"
   rm .claude/TESTS_UNLOCKED
   chmod -R a-w app/src/test/java/com/example/petstore/contract app/src/test/resources/contract
   cd app && ./mvnw -q verify && cd ..
   git push -u origin HEAD && gh pr create --fill
   gh pr merge --squash --delete-branch && git switch main && git pull
   git tag contract-suite-approved && git push origin contract-suite-approved
   ```

## Phase 6 — Slices  [Sonnet, one fresh session per task, Auto mode]
Order: **T-SHARED → T-CATALOG → T-CART → T-SIGNON → T-CUSTOMER → T-ORDER**. Branch `task/<ID>` each.

> Do task \<ID\> from `docs/tasks.md`. Follow CLAUDE.md "Working a task": remove only this slice's tag from
> `contract.pending`, run its contract tests and confirm they fail for the expected reason, then work test-first with
> unit tests next to the code. End with the demo walkthrough in the plan-of-record entry.

Before each merge: the working-rhythm checks above, plus start the app and click through the slice's demo.
Skim the main classes so you can explain them in the review. Tag `main` with `slice-<name>` after each merge.

Reviewer (`.claude/agents/reviewer.md`, now on Sonnet): run it at least once on the whole change set before
Phase 7, and on any slice that felt messy:
> Use the reviewer subagent to review task \<ID\>: the commits on this branch compared with main.

- **REQUEST CHANGES:** paste the blocker and should-fix findings into a Sonnet session: "Fix these review findings
  for task \<ID>". Then re-check.
- **Questions for the human:** answer them yourself; a design change follows the change-control protocol.
- You approve every merge. The reviewer is a second opinion, not a sign-off.

Near the end, also run the built-in security review on the whole change set.

## Phase 7 — Harden and present  [Sonnet, then Opus for the summary]
Tasks: **T-CI → T-README → T-EVIDENCE** (→ optional **T-MONGO-SPIKE** on its own branch).

> Do task \<ID\> from `docs/tasks.md`.

- **T-CI:** you push; the green run on GitHub is the test. The Gitleaks proof uses a throwaway branch that is never
  merged. Afterward, consider branch protection on `main` (require PR + passing CI).
- **T-README:** follow it yourself from a fresh clone; record the walkthrough in the plan of record.
- **T-EVIDENCE:** generate the numbers yourself:
  ```bash
  scripts/repeat-verify.sh 5
  python3 scripts/equivalence_matrix.py
  git diff --stat contract-suite-approved -- '**/src/test/**/contract/**'   # must print nothing
  scripts/check-legacy.sh
  ```
  Then [Opus]:
  > Fill in `docs/executive-summary.md` from `docs/templates/executive-summary.md`. Take every number from
  > `docs/equivalence-matrix.md`, the repeat-verify output I paste below, the JaCoCo report, `docs/discovery/audit.md`
  > and the ADRs; cite the source for each. Do not estimate or round up. Where evidence is missing, write "not measured".
  > <paste repeat-verify output>
- **T-MONGO-SPIKE:** only if time and usage allow; `main` stays untouched.

Present the executive summary first in the review; the matrix, ADRs, audit and plan of record are the backup.

## Change control (any phase)
> Run the "never assume" protocol: propose options, wait, then update docs + ADR + plan-of-record.
