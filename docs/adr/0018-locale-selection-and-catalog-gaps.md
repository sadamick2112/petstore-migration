# ADR-0018: Locale selection and localized catalog gaps

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-12, AUD-57, AUD-63, AUD-65, AUD-66; open question 21; `waf.md`, `petstore-webapp.md`

## Context
- `changelocale.do` uses `ClientStateFlowHandler`, which Base64-decodes and **Java-deserializes** client-supplied
  hidden fields, then forwards to the `referring_screen` named in the request (AUD-12).
- Locale rules (AUD-63): (1) the session locale defaults to `en_US`; (2) `changelocale.do` updates the session and the
  cart; (3) `?locale=` overrides for one request; (4) an unknown locale falls back to the default; (5) sign-on and
  customer create/update set the locale from the profile; (6) sign-off keeps it.
- `web.xml` settings: 15-minute session timeout, default locale `en_US`, locales `en_US,ja_JP,zh_CN`, UTF-8 request
  encoding (AUD-57).
- EST-15 has no ja_JP row (28 en, 27 ja, 28 zh items); what the ja item page shows is unconfirmed (AUD-65, open
  question 21).
- The request is forced to UTF-8, but the `TemplateServlet` error path writes ISO-8859-1 (AUD-66).

## Options considered
Locale change (AUD-12):
1. **A plain parameter, then a redirect to an allow-listed return page (chosen).** The user stays on the same page.
2. Always redirect to `main.screen`. Simpler; the user loses their page.

EST-15 in ja_JP (open question 21):
1. **A localized not-found page; EST-15 is absent from ja lists (chosen).**
2. Fall back to en_US text and price. Invents behavior and mixes currencies.

The other findings were accepted as proposed.

## Decision
- `changelocale.do?locale=xx` sets the session locale through a Spring `LocaleResolver` and updates the cart's locale.
  It redirects to the referring screen only if that is a known screen path of this app; otherwise to `main.screen`.
  Nothing is deserialized (AUD-12: Fix, Preserve "stay on the same page").
- All six AUD-63 rules are preserved.
- Session timeout 15 minutes, default locale `en_US`, supported locales `en_US`, `ja_JP`, `zh_CN`, UTF-8: moved into
  `application.yml` (AUD-57: Preserve).
- UTF-8 is forced on both request and response, including error pages (AUD-66: Fix).
- The seed data stays as is (AUD-65: Preserve). In ja_JP, EST-15 does not appear in product, search or cart lists, and
  its item page returns the localized not-found page. An EST-15 line already in the cart when the user switches to
  ja_JP shows en_US text, has no price and cannot be purchased (ADR-0020 addendum).

## Consequences
- Contract tests: **parity** for the locale rules and per-locale content. **Deviation** (ADR-0018) for the EST-15 ja
  page (legacy outcome unconfirmed) and for the locale-switch mechanism (only the redirect target is observable).

## Addendum (2026-12-05): unknown catalog IDs
No ADR covered `category.screen`, `product.screen` or `item.screen` with an ID that does not exist. Legacy
`getCategory`/`getProduct`/`getItem` return null (`GenericCatalogDAO.java:174,227,294`); the rendered outcome is
unconfirmed. Options offered: (1) **localized 404 (chosen)**; (2) render an empty page with 200. Rule: any category,
product or item ID with no row in the current locale (an unknown ID, or EST-15 in ja_JP) returns the localized 404
page. Contract tests: **deviation** (ADR-0018).

## Addendum (2026-12-05): FR-16 return keeps the query string
Raised in T-CT-SHARED. design-spec §3 said the redirect goes to "the `Referer` path", which would drop the query
(e.g. `category_id`) and leave the user on a different page. In legacy, `ClientStateTag` re-posted the page's request
parameters as hidden fields and `ClientStateFlowHandler` forwarded to the referring screen in that same request, so
the user came back to the same page with its parameters
(`LS/waf/src/view/taglibs/com/sun/j2ee/blueprints/taglibs/smart/ClientStateTag.java:123-160`,
`ClientStateFlowHandler.java:70-101`); AUD-12 says "Preserve: the user stays on the same page".
Options offered: (1) **keep the `Referer` query string (chosen, owner)**; (2) path only; (3) leave it untested.
Rule: if the `Referer` path is a known screen of this context, the redirect is that path plus its query string;
otherwise `main.screen`. Nothing from the request is deserialized. Contract tests: **deviation** (ADR-0018).
