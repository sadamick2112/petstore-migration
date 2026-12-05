# ADR-0019: Catalog browse, search and paging

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-20, AUD-44, AUD-46, AUD-49, AUD-58, AUD-59, AUD-61; open questions 5, 6 and 8; `catalog.md`

## Context
- Search binds every value; keywords are bound as `%kw%`, and `%`/`_` typed by the user act as wildcards. Keywords are
  OR-ed (AUD-20).
- Keywords have no count limit, and an upper-case keyword never matches because the column is lower-cased but the
  keyword is not (AUD-44, open question 5).
- Search results show **unit cost**; cart and order charge **list price**; the item page shows both (AUD-46, open
  question 6).
- `getItems` swaps `category` and `productId` on product-page items; no screen shows them from that call (AUD-49).
- `<waf:cache>` keeps rendered HTML for 300 seconds with no eviction (AUD-58, open question 8).
- There are two catalog read paths (JSP "fast lane" and EJB), a session-scoped `CatalogHelper`, and a transaction
  around every page render (AUD-59).
- Paging uses `start` and `count`, default 0 and 2 (the sidebar uses 5). `count` has no upper bound; a non-numeric
  value throws (AUD-61).

## Options considered
- Search case (OQ5): **fix the case quirk and cap at 10 keywords (chosen)**, or keep the quirk and add only the cap.
- Search price (OQ6): **keep showing unit cost (chosen)**, or show list price.
- Caching (OQ8): **no caching (chosen)**, or a bounded Spring Cache.
- The other findings were accepted as proposed.

## Decision
- Search: bound parameters, OR of keywords across name, category and description, as legacy (AUD-20: Preserve).
  Keywords are lower-cased (using `Locale.ROOT`) before matching, so search is case-insensitive. Only the first 10
  keywords are used (AUD-44: Fix).
- User-typed `%` and `_` keep acting as wildcards, as in legacy (AUD-20: Preserve).
- The search results page shows unit cost; cart and order use list price (AUD-46: Preserve).
- Item fields are mapped correctly (AUD-49: Fix; no visible change).
- No catalog caching. Every request reads the database (AUD-58: Fix). Caching is a follow-up if profiling shows a need.
- One catalog query API in the `catalog` module, used by every screen and by the cart. No transaction around
  rendering (AUD-59: Fix).
- Paging keeps `start` and `count`, their defaults (0 and 2; sidebar 5) and next/previous links. Queries use
  LIMIT/OFFSET. `count` is capped at 50. A non-numeric or negative value falls back to the default
  (AUD-61: Preserve + Fix).

## Consequences
- Contract tests: **parity** for browse, paging defaults, OR semantics with lower-case keywords, and unit cost on
  search. **Deviation** (ADR-0019) for upper-case matching, the 10-keyword cap, the `count` cap and the invalid-input
  fallback (legacy: an exception).
- Catalog changes are visible immediately (legacy could be up to 5 minutes stale).
