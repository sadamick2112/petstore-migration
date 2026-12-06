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

## Addendum (2026-12-05): structural drift, field order, text tables
Raised in T-BUNDLES. The ja/zh JSP copies differ from English in structure as well as wording. For example:
- `ja/signon_failed.jsp:52` adds a link back to the sign-on page;
- `ja/mylist.jsp:81` adds a subtitle;
- `ja/signoff.jsp` drops English's "You may sign in again" link;
- the ja/zh account forms add 月/年 labels;
- ja and zh reorder the address fields.

Owner decisions:
- **Empty = absent.** Every element has one key. A template renders an element only when its message in the
  current locale is non-empty. An element English lacks has an empty base value. An element a ja/zh copy lacks has
  an empty value in that bundle, so the English text does not show through. Only the keys in
  `app/src/test/resources/i18n/empty-keys.tsv` (each with legacy file:line evidence) may be empty. A unit test
  enforces this. This was chosen over normalizing to the English structure (which loses ja/zh text) and over
  per-locale fragments (which break one template set).
- **English field order.** One template set uses the English field order in every locale. Each label key is bound
  to its field (for example `customer.zip` = 郵便番号 in ja_JP), so labels stay paired with their values. FR-19
  checks text, not order. This was chosen over per-locale field order.
- **Shared English JSPs.** Where a ja/zh screen definition uses the shared English JSP (`main.jsp`,
  `advice_banner.jsp`), the ja/zh bundles have no entry, and the base text shows, as in legacy.
- **Keys** are `<screen>.<element>`: the `screendefinitions_*.xml` screen name, or the fragment name (`banner`,
  `sidebar`, `footer`, `mylist`). Titles are `<screen>.title`. `signon_create` is left out: its JSP does not exist
  and it has no URL (design-spec §2).
- **Text tables.** `app/src/test/resources/contract/text/<locale>.tsv` (UTF-8, columns `key`, `text`, `source`)
  records what each locale's legacy screen shows, with `P/docroot/<file>:<line>` evidence. The FR-19 contract tests
  read them. Both the tables and the bundles are generated from the legacy files by `scripts/extract_bundles.py`
  through `scripts/bundles/map.txt`, so the tables do not depend on the bundles.

## Addendum (2026-12-05): legacy text kept on purpose; locked tables protected
Raised by the Phase 4 review. Owner decisions:
- **`general_error.message` keeps the legacy wording** ("…The server got the following error.", `P/docroot/general_error.jsp:66-68`
  and the ja/zh copies), for FR-19 parity. FR-72 forbids showing the error itself. The correlation-ID line
  (`general_error.correlation_id`) is what follows the sentence on the page.
- **The footer keeps the legacy Sun copyright line and the Java BluePrints, Java Software and Sun links**
  (`footer.*`, `P/docroot/footer.jsp:49-63`), for FR-19 parity.
  - The license allows the program's text to be redistributed as part of the Program. It excludes the graphics.
  - ADR-0025's "no Sun or Java marks" applies to images only.
- **The locked text tables are protected.** `scripts/extract_bundles.py` refuses to change anything under
  `app/src/test/resources/contract/` unless `.claude/TESTS_UNLOCKED` exists, and then it writes nothing at all.
  `--check` compares without writing. A Bash-run script is not caught by the edit hook, so the guard sits in the
  script (review finding S1).
