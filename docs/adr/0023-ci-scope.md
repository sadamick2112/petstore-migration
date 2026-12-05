# ADR-0023: CI scope

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** ADR-0021, ADR-0022; CLAUDE.md (Git: the owner pushes)

## Context
The legacy app has no build automation beyond Ant. The technology guide proposed GitHub Actions, JaCoCo, Spotless,
Dependabot and CodeQL, with SonarCloud and Gitleaks optional. The owner pushes; nothing should leave the repository
automatically.

## Options considered
Scope:
1. CI only: `verify`, report artifacts, CodeQL, Dependabot; no deployment.
2. CI plus a container image published to GHCR.
3. **Minimal CI: only the build (chosen).**

Add-ons (choose any): **Gitleaks (chosen)**; repeat-verify nightly; PIT; SonarCloud (**recorded as a follow-up**).

## Decision
- One GitHub Actions workflow on push and pull request, JDK 21:
  - `./mvnw verify` (formatting, compile with `-Werror`, unit + contract tests, JaCoCo gate);
  - `./mvnw verify -Pe2e` (Playwright journeys, ADR-0022);
  - Gitleaks secret scan.
- No deployment, image build or publishing.
- **Out of scope (follow-up):** CodeQL, Dependabot, SonarCloud (needs a `SONAR_TOKEN` secret the owner would create).
- **Optional (not scheduled):** PIT mutation testing, `scripts/repeat-verify.sh` in CI.

## Consequences
- CI proves the build and tests; security static analysis and dependency updates are manual until the follow-ups.
- Gitleaks backs the "no secrets in the repo" rule.
- The equivalence report is generated locally (or added to CI later); executive-summary numbers still come only from
  generated reports.

## Addendum (2026-12-05): equivalence report and pending gate in CI
Aligns with PLAYBOOK Phase 7 and the ADR-0022 addenda. The workflow also:
- runs `scripts/equivalence_matrix.py` after the tests and uploads `docs/equivalence-matrix.md` as a build artifact;
- fails if `contract.pending` in `app/pom.xml` is not empty.

It still publishes nothing.
