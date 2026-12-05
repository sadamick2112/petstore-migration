# ADR-0003: Server-rendered UI with Thymeleaf, legacy URLs and message bundles

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-21, AUD-62, AUD-77; open question 9 (`inventory.md` §7)

## Context
The legacy UI is JSP plus WAF templates. URLs end in `*.screen` (rendered by `TemplateServlet`) or `*.do` (actions
through `MainServlet`). Routing is wired by class-name strings in `mappings.xml` and `screendefinitions_*.xml`, so
typos only fail at runtime (AUD-77). There are no resource bundles: each of the three locales has its own
screen-definition file and its own copy of 21 JSPs, and the copies have drifted (AUD-62). All user and database
values are escaped through JSTL `c:out` (AUD-21). Sources: `audit.md`, `petstore-webapp.md`, `waf.md`.

## Options considered
UI stack:
1. **Thymeleaf, keeping the legacy URLs (chosen).** Contract tests can drive the same URLs as legacy.
2. Thymeleaf with new RESTful paths. Every URL change becomes a deviation.
3. SPA (React/Vue) over a JSON API. Biggest change; adds a JS toolchain not in the technology guide.

Localized templates:
1. **One template set plus message bundles, with the visible text kept as extracted (chosen).**
2. The same, but translating the untranslated ja/zh strings. Changes the visible text; needs native-speaker review.
3. en_US only. Drops the per-locale prices (AUD-64) from scope.

## Decision
- Spring MVC controllers keep the legacy `*.screen` and `*.do` URLs and the screen flow. Mappings are
  compile-time-checked controller methods, not XML (AUD-77: Preserve URLs, Fix wiring).
- Thymeleaf with layout fragments replaces `template.jsp` and the screen definitions.
- One template set. Screen text moves into `messages_en_US`, `messages_ja_JP` and `messages_zh_CN`, extracted from
  each locale's JSPs and screen definitions. Legacy drift (for example, partly English ja titles) is kept as
  extracted (AUD-62).
- All user and database values use `th:text` (escaped). `th:utext` is never used for data (AUD-21).

## Consequences
- Contract tests: **parity**. The URLs, screens and visible text per locale match legacy.
- The bundle extraction is a mechanical, reviewable step. Missing strings fall back per Spring `MessageSource` rules,
  which must be configured so that a missing ja/zh key shows the legacy text rather than a key name.
- A state-changing link that becomes a POST (ADR-0011) keeps its path; only the method changes.
