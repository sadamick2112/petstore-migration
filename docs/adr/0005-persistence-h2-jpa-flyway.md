# ADR-0005: Persistence: H2, Spring Data JPA, Flyway, seed per profile

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-7, AUD-8, AUD-9, AUD-25, AUD-28, AUD-55, AUD-56, AUD-60

## Context
Legacy persistence (`inventory.md` §4, `catalog.md`, `customer.md`):
- Cloudscape behind an XA datasource.
- Catalog tables are created and seeded **lazily over HTTP**: `index.jsp` → `populating.jsp` → `/Populate`. The
  first visitor decides the seed state (AUD-60).
- `/Populate` is unauthenticated, accepts GET, can drop and recreate tables (AUD-7), has an open redirect (AUD-8),
  and `populating.jsp` has an XSS (AUD-9).
- CMP tables are created by the RI on deploy.
- Catalog SQL is fetched over HTTP from the app itself (AUD-55). The DAO class and dialect are chosen by env-entries
  and reflection (AUD-56).
- Every transaction attribute is `Required`; one transaction per user action (AUD-28).
- The seed file holds demo users and demo card numbers (AUD-25).

## Options considered
Database:
1. **H2 (chosen).** In-memory for tests, file-based for local runs. Nothing to install.
2. PostgreSQL via Docker Compose and Testcontainers. Docker becomes a prerequisite.
3. H2 plus a Postgres profile. Two dialects to keep working.

Schema and seed:
1. **Flyway, with seed data in a profile-scoped location (chosen).**
2. Liquibase. A tool not in the technology guide.
3. `schema.sql`/`data.sql`. No versioning.

Data access:
1. **Spring Data JPA in every module (chosen).**
2. JPA, plus `JdbcClient` with the legacy SQL for the catalog. Two styles to maintain.

## Decision
- H2: in-memory for tests, file-based for local runs. The JDBC URL and credentials come from `application.yml`
  profiles and environment variables; no real credentials in the repo (ADR-0014).
- Flyway versioned migrations own the schema. Seed data is ported from `Populate-UTF8.xml` (5 categories,
  16 products, 28 items, 3 locales, 4 demo users and customers) into a separate Flyway location that only the `dev`
  and `test` profiles enable. Demo passwords are BCrypt-hashed in the migration (ADR-0012). Demo card numbers are
  stored encrypted (ADR-0013). All demo data is labeled as demo (AUD-25: Preserve).
- No HTTP seeding endpoint: `/Populate`, `populating.jsp` and their redirects are not ported (AUD-7, AUD-8, AUD-9:
  Fix).
- Spring Data JPA entities and repositories, owned by each module, behind module repository interfaces. Catalog
  queries are repository methods or JPQL in code; nothing is fetched at runtime (AUD-55: Fix). The legacy
  `CatalogDAOSQL.xml` is the specification of query semantics only.
- Spring dependency injection replaces env-entry and reflection lookups (AUD-56: Fix).
- `@Transactional` at the service boundary, one transaction per user action (AUD-28: Preserve). No transaction
  around page rendering (ADR-0019).

## Consequences
- Every run starts from the same known data. Test classes reset to it (ADR-0022).
- The seed content is the main source for catalog contract tests: **parity**.
- The repository interfaces are the swap point for the MongoDB spike (ADR-0024).
