# ADR-0002: Spring Modulith module boundaries

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** `docs/discovery/inventory.md` §2 (component map); ADR-0003, ADR-0007

## Context
The legacy petstore EAR bundles these components: catalog, customer (with contactinfo, address, creditcard), signon,
cart, uidgen, asyncsender, purchaseorder (value classes only) and xmldocuments, plus the WAF web and EJB tiers and
servicelocator (`inventory.md` §2). CLAUDE.md requires one top-level package per module under `com.example.petstore`,
with modules talking only through public APIs or application events.

## Options considered
1. **Five vertical slices plus `shared` (chosen).** `catalog`, `customer`, `signon`, `cart`, `order`, and a small
   `shared` module.
2. Four slices, with signon merged into an `account` module. Fewer boundaries, but loses the legacy signon/customer
   split.
3. One module per legacy component (catalog, customer, signon, cart, uidgen, asyncsender, purchaseorder, …).
   Most traceable, but many tiny modules with no behavior of their own.

Web layer placement:
1. **Controllers and templates inside each module (chosen).**
2. One separate `web` module calling module APIs, mirroring WAF's central front controller.

## Decision
| Module | Owns | Legacy source |
|---|---|---|
| `catalog` | categories, products, items, per-locale details, search, paging | catalog |
| `customer` | customer, account, profile, contact info, address, credit card | customer, contactinfo, address, creditcard |
| `signon` | users, credentials, sign-on, sign-up step 1 | signon |
| `cart` | session cart | cart |
| `order` | checkout, order ID, `OrderPlaced` event, PurchaseOrder 1.1 XML, OPC stub adapter | purchaseorder, uidgen, asyncsender, xmldocuments |
| `shared` | locale support, money type, layout fragments, error pages | WAF view/template, encodingfilter, util |

- Each module owns its Spring MVC controllers (HTML and REST, see ADR-0004) and its Thymeleaf templates.
- Modules talk through their public API package or through application events. Nothing reaches another module's
  `internal` package. `ModularityTests` enforces this.
- servicelocator and the WAF controller/EJB tiers have no module: dependency injection and Spring MVC replace them.

## Consequences
- Each slice can be built and tested on its own (`@ApplicationModuleTest`).
- `order` depends on `cart` and `customer` APIs. The OPC hand-off stays inside `order` (ADR-0007).
- `shared` must stay small. Business logic does not go there.
- Contract tests: none directly.
