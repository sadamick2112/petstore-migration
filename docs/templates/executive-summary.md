# Executive Summary — Java Pet Store 1.3.1_02 → Java 21 / Spring Boot

> Template. Claude fills it in during Phase 7 from the docs and generated reports.
> Every number here must come from a generated report (cited), never typed from memory.

## 1. Outcome in one paragraph
<What was migrated, to what, whether it runs, and the headline equivalence result,
e.g. "N of M contract-verified requirements pass; K behaviors verified by design review only; J not verifiable
without a running legacy system (follow-up).">

## 2. Scope
| In scope | Out of scope (follow-up) |
|---|---|
| petstore web app: catalog, search, sign-on, account, cart, checkout | OPC, supplier, admin client (brief: "petstore only") |
| Order hand-off to fulfillment (as an event) | Real broker integration for the order event |
| ... | Runtime side-by-side comparison with a running legacy app |

## 3. Functional equivalence
Source: `docs/equivalence-matrix.md` (generated from JUnit reports).

| Slice | Requirements | Contract-verified | Passing | Design review only | Not verified |
|---|---|---|---|---|---|
| Catalog and search | | | | | |
| Sign-on and account | | | | | |
| Cart | | | | | |
| Checkout and order | | | | | |
| **Total** | | | | | |

**How equivalence was established.** The legacy app was not run (no J2EE 1.3 runtime available within the timebox).
Expected behavior was derived from static legacy evidence: seed SQL, screen/request mappings, sign-on configuration,
session-bean logic, and the order XML DTD. Each requirement in `requirements.md` cites that evidence, and each
contract test cites its requirement ID.

**Verification levels.**
- **Contract**: an automated test asserts the legacy-derived expected behavior and passes.
- **Design review**: behavior verified by reading legacy and new code side by side; no automated test.
- **Not verified**: needs a running legacy system; listed as follow-up.

## 4. Legacy audit: what was fixed, preserved, or deferred
Source: `docs/discovery/audit.md` and the ADRs it links.

| Area | Findings | Fixed in migration | Preserved | Follow-up |
|---|---|---|---|---|
| Security | | | | |
| Data integrity and concurrency | | | | |
| Operability | | | | |
| Code health | | | | |

Notable intentional deviations from legacy behavior (each with an ADR and a passing test):
| Audit ID | Legacy behavior | New behavior | ADR | Test |
|---|---|---|---|---|
| | | | | |

## 5. Determinism and test trustworthiness
| Check | Evidence | Result |
|---|---|---|
| Repeated runs give identical results | `scripts/repeat-verify.sh` (N runs) / CI log | |
| Tests pass in random order | JUnit random method/class order enabled | |
| Fixed clock, timezone, locale | `Clock` bean in tests; `-Duser.timezone=UTC -Duser.language=en` | |
| Fixed seed data, isolated DB per test class | Flyway seed from legacy SQL; fresh in-memory DB | |
| Deterministic IDs | Order IDs from a sequence seeded like the legacy counter | |
| Contract tests unchanged since approval | `git diff <approval-commit> -- '**/src/test/**/contract/**'` is empty | |
| Tests can detect wrong behavior (optional) | PIT mutation score for domain modules | |

## 6. Quality and engineering
| Item | Status | Evidence |
|---|---|---|
| Build and tests on every push (GitHub Actions) | | |
| Line/branch coverage (JaCoCo) | | |
| Module boundaries enforced (Spring Modulith `ModularityTests`) | | |
| Formatting/style (<standard>) enforced in CI | | |
| Dependency updates (Dependabot) / code scanning (CodeQL) | | |
| No secrets in repo | | |

## 7. Key decisions
| ADR | Decision | Why |
|---|---|---|
| 0001 | Re-platform off J2EE 1.3 to Spring Boot; keep Jakarta APIs where Spring uses them | Brief fixes the runtime; nothing modern runs EJB 2.x |
| 0002 | Direct to Java 21, no intermediate JDK step | Legacy code is replaced, not upgraded |
| ... | | |

## 8. Known gaps, risks and follow-ups
| Item | Why it matters | Proposed next step |
|---|---|---|
| No runtime comparison with legacy | Static derivation may miss runtime-only behavior | Run legacy in a container; record/replay HTTP traffic against both |
| Non-functional areas absent in legacy (observability, scalability, resilience...) | Production readiness | Customer follow-up |
| ... | | |

## 9. How AI was used, and how its output was controlled
<Models per phase, human approval gates, locked contract tests, "never assume" protocol, ADR count,
plan-of-record entry count.>
