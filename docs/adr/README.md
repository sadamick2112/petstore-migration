# Architectural Decision Records

Decisions for the Pet Store migration. Each ADR has: status, context, options considered, decision, consequences.
ADRs 0001–0025 record the Phase 2 interview (2026-12-05). ADRs 0026–0027 and the addenda to 0012, 0016, 0017, 0018
and 0022 record the Phase 3 design review (2026-12-05). Later decisions append new numbers; an accepted ADR is
changed only by an addendum or a superseding ADR.

**Parity vs deviation.** Each ADR's Consequences section says which contract tests it affects as *parity* (matches
legacy) or *deviation* (an approved difference). Deviation tests carry the ADR ID in their display name
(ADR-0022).

## Index

| ADR | Title |
|---|---|
| [0001](0001-platform-and-dependency-baseline.md) | Platform and dependency baseline (addendum: Spring Boot 3.5.x pinned) |
| [0002](0002-module-boundaries.md) | Spring Modulith module boundaries |
| [0003](0003-ui-thymeleaf-legacy-urls-bundles.md) | Server-rendered UI with Thymeleaf, legacy URLs and message bundles |
| [0004](0004-rest-api.md) | Thin REST API under /api/v1 |
| [0005](0005-persistence-h2-jpa-flyway.md) | Persistence: H2, Spring Data JPA, Flyway, seed per profile |
| [0006](0006-order-id-sequence.md) | Order ID from a database sequence, "1001"+n format |
| [0007](0007-order-handoff-modulith-event.md) | Order hand-off: Modulith event, publication registry, PO 1.1 XML at the edge (addendum: async hand-off, failure scope) |
| [0008](0008-dummy-card-on-orders.md) | Dummy card on orders: keep it, fix the swapped fields, mask the number |
| [0009](0009-authentication-and-sign-up.md) | Authentication and sign-up with Spring Security |
| [0010](0010-protected-pages-and-path-matching.md) | Protected pages and path matching |
| [0011](0011-csrf-and-post-for-state-changes.md) | CSRF protection and POST for state-changing links |
| [0012](0012-password-hashing-and-registration-rules.md) | Password hashing and registration rules (addendum: rule violations re-render the form) |
| [0013](0013-card-data-encrypted-and-masked.md) | Card data encrypted at rest and masked on screen |
| [0014](0014-transport-cookies-secrets-logging.md) | Transport, cookies, secrets and sensitive logging |
| [0015](0015-error-handling-and-logging.md) | Error handling and logging |
| [0016](0016-server-side-form-validation.md) | Server-side form validation (addendum: option lists) |
| [0017](0017-money-bigdecimal-per-currency-scale.md) | Money as BigDecimal with per-currency scale (addenda: tests assert amount and currency code; XML amount tests cite ADR-0007) |
| [0018](0018-locale-selection-and-catalog-gaps.md) | Locale selection and localized catalog gaps (addendum: unknown IDs → 404) |
| [0019](0019-catalog-browse-search-paging.md) | Catalog browse, search and paging |
| [0020](0020-cart-behavior.md) | Cart behavior (addendum: failed-checkout tests cite ADR-0007) |
| [0021](0021-coding-standard.md) | Coding standard |
| [0022](0022-test-strategy.md) | Test strategy (addenda: FR vs NFR rows; slice tags and pending list; latest-slice tagging) |
| [0023](0023-ci-scope.md) | CI scope (addendum: equivalence report and pending gate in CI) |
| [0024](0024-mongodb-branch-spike.md) | MongoDB stretch goal as a branch spike |
| [0025](0025-placeholder-images.md) | Placeholder images (amended: AI-generated images of the same subjects; legacy image map with `legacy-images`) |
| [0026](0026-demo-credential-prefill.md) | Demo credential pre-fill only with the demo seed |
| [0027](0027-context-root-and-landing.md) | Context root /petstore and landing page |
| [0028](0028-default-profile-dev.md) | Default to the `dev` profile when no profile is set |

## Audit findings → ADR

| Finding | ADR | Finding | ADR | Finding | ADR | Finding | ADR |
|---|---|---|---|---|---|---|---|
| AUD-1 | 0009 | AUD-21 | 0003 | AUD-41 | 0016 | AUD-61 | 0019 |
| AUD-2 | 0009 | AUD-22 | 0011 | AUD-42 | 0020 | AUD-62 | 0003 |
| AUD-3 | 0010 | AUD-23 | 0014 | AUD-43 | 0020 | AUD-63 | 0018 |
| AUD-4 | 0010 | AUD-24 | 0014 | AUD-44 | 0019 | AUD-64 | 0017 |
| AUD-5 | 0010 | AUD-25 | 0005 | AUD-45 | 0017 | AUD-65 | 0018 |
| AUD-6 | 0010 | AUD-26 | 0014 | AUD-46 | 0019 | AUD-66 | 0018 |
| AUD-7 | 0005 | AUD-27 | 0010 | AUD-47 | 0007 | AUD-67 | 0001 |
| AUD-8 | 0005 | AUD-28 | 0005 | AUD-48 | 0020 | AUD-68 | 0007 |
| AUD-9 | 0005 | AUD-29 | 0007 | AUD-49 | 0019 | AUD-69 | 0001 |
| AUD-10 | 0015 | AUD-30 | 0007 | AUD-50 | 0015 | AUD-70 | 0001 |
| AUD-11 | 0015 | AUD-31 | 0020 | AUD-51 | 0015 | AUD-71 | 0001 |
| AUD-12 | 0018 | AUD-32 | 0007 | AUD-52 | 0015 | AUD-72 | 0001 |
| AUD-13 | 0012 | AUD-33 | 0006 | AUD-53 | 0015 | AUD-73 | 0001 |
| AUD-14 | 0012 | AUD-34 | 0006 | AUD-54 | 0015 | AUD-74 | 0007 |
| AUD-15 | 0009 | AUD-35 | 0006 | AUD-55 | 0005 | AUD-75 | 0001 |
| AUD-16 | 0014 | AUD-36 | 0007 | AUD-56 | 0005 | AUD-76 | 0022 |
| AUD-17 | 0013 | AUD-37 | 0020 | AUD-57 | 0018 | AUD-77 | 0003 |
| AUD-18 | 0013 | AUD-38 | 0009 | AUD-58 | 0019 | | |
| AUD-19 | 0008 | AUD-39 | 0009 | AUD-59 | 0019 | | |
| AUD-20 | 0019 | AUD-40 | 0016 | AUD-60 | 0005 | | |

## Open questions (`docs/discovery/inventory.md` §7) → ADR

| OQ | Topic | ADR | OQ | Topic | ADR |
|---|---|---|---|---|---|
| OQ1 | Replacing the queue | 0007 | OQ13 | Card data at rest and on screen | 0013 |
| OQ2 | Persisting orders | 0007 | OQ14 | General error handling | 0015 |
| OQ3 | Order ID format | 0006 | OQ15 | Password policy | 0012 |
| OQ4 | Hard-coded card | 0008 | OQ16 | JMS transaction | 0007 |
| OQ5 | Search case | 0019 | OQ17 | Empty-cart checkout ID gap | 0006 |
| OQ6 | Search price | 0019 | OQ18 | Unmapped errors | 0015 |
| OQ7 | Cart line order | 0020 | OQ19 | Missing required fields | 0016 |
| OQ8 | Catalog caching | 0019 | OQ20 | Unknown item ID | 0020 |
| OQ9 | Templates | 0003 | OQ21 | EST-15 in Japanese | 0018 |
| OQ10 | GET links | 0011 | OQ22 | Exact XML output | 0007 |
| OQ11 | Sign-up | 0009 | OQ23 | Sign-on with no saved URL | 0009 |
| OQ12 | Protected order/edit pages | 0010 | OQ24 | Mismatched account values | 0016 |

## Deferred
- (None. The MongoDB spike's order-history question was decided on 2026-12-06: catalog only, ADR-0024 addendum.)
