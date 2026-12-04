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
