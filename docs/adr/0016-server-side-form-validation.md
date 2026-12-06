# ADR-0016: Server-side form validation

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-40, AUD-41; open questions 19 and 24; `customer.md`, `purchaseorder.md`

## Context
- When required contact fields are missing, `extractContactInfo` returns null and stores an exception that no code
  reads. The null then causes an NPE and an HTTP 500. A missing parameter causes an NPE on `.trim()`. The only guard
  is client-side JavaScript (AUD-40, open question 19; the legacy outcome is most likely a 500).
- In the card checks, all four "missing" tests check `creditCardNumber` (a copy-paste bug). There is no card-number
  format or expiry validation (AUD-41).
- The create and edit account screens use different option values ("Meow Club" vs "Meow Card", and different year
  ranges), so a stored value may not appear in the edit list (open question 24).

## Options considered
1. **Jakarta Bean Validation, re-rendering the form with field errors (chosen).**
2. Validate on the server but send failures to `general_error`. Less UI work, poor UX.

The card-field checks and the shared option list were accepted as proposed.

## Decision
- Order, account create and account edit forms are validated on the server with Jakarta Bean Validation. On failure
  the same form re-renders with localized field messages and the entered values kept (AUD-40: Fix).
- Required contact fields are preserved: last name, first name, street, city, state, postal code, phone (billing and
  shipping on the order form; contact on the account form) (AUD-40: Preserve).
- Each card field is validated on its own: number (digits, with spaces or dashes allowed, sensible length), type (one
  of the listed types), expiry month and year (from the lists) (AUD-41: Fix).
- Create and edit share one option list for card types and expiry years. A stored value that is not in the list is
  still shown, selected, so editing never silently changes it (open question 24).
- Client-side checks may stay, but the server is the authority.

## Consequences
- Contract tests: **parity** for which fields are required. **Deviation** (ADR-0016) for the re-rendered form (legacy:
  HTTP 500), the per-field card checks and the unified option list.
- The exact option values and messages are listed in `design-spec.md`.

## Addendum (2026-12-05): option lists
Checked against `P/docroot/create_customer.jsp:144-172` and `P/docroot/edit_customer.jsp:230-263`. The seed rows hold
card types `Meow Card` and `VISA` and expiry `04/04` (`P/docroot/populate/Populate-UTF8.xml:105-193`); neither list
contains them. Decision (owner's choice from three):
- Card types: `Java(TM) Card`, `Duke Express`, `Meow Card` (value = label; create's `Meow Club` value is dropped).
- Expiry month: `01`–`12`. Expiry year: `2001`–`2005` (the union of both screens).
- A stored value that is not in a list (for example `VISA`, or year `04`) is rendered as an extra option, selected,
  and is accepted if it is submitted unchanged. Any other value outside the list is a field error.

## Addendum (2026-12-05): option lists in every locale
Raised in T-BUNDLES. The addendum above was checked against the English JSPs only. The ja/zh copies offer other
state options: ja 東京都/大阪府/長野県 (`P/docroot/ja/enter_order_information.jsp:102-104`), zh 江苏省/北京市/上海市
(`P/docroot/zh/create_customer.jsp:74-76`). They also carry other option values, such as `Blue Jay Club` in
`P/docroot/ja/create_customer.jsp:137`. Owner decision:
- The design-spec §8 value lists apply in every locale. The ja/zh state lists and their other option values are
  not used.
- Where legacy translates a label for one of those same values, it is in the bundles: country (アメリカ, 美国, …),
  language and favourite category.
- State labels show the English labels in every locale: "California" on the account forms, "CA" on the order form,
  as in en legacy (`scripts/bundles/map.txt` `[fallback]`).
- Card types, months and years are value = label, and are not bundle text.
- The FR-19 text tables leave the dropped ja/zh options out.

## Addendum (2026-12-05): how contract tests recognize a field error
Raised by the contract-suite review (finding S3). FR-37, FR-46, FR-54 and FR-62 require a field error, but the
messages are new keys (design-spec §8) with no legacy text. Options offered: (1) **assert the English base-bundle
text in en_US (chosen, owner)**; (2) a markup convention; (3) re-render only. The tests read the text from
`messages.properties` by key, the only source for these new strings, and cite the key. ja_JP and zh_CN fall back
to the same base text (OOS-12), so only en_US is asserted.

## Addendum (2026-12-06): state and country on the order form (T-ORDER review)
The order form offers only the §8 lists and, unlike the account forms, never adds a stored value as an option (the locked
FR-58 test requires exactly three states). Raised by the reviewer: the demo state `CA` is not in the list, so the browser
would silently submit California. Decision (owner: fix): the legacy codes `CA`, `NY`, `TX` select their option; any other
stored state or country leaves an empty selected option. The state is required, so the user must choose; country is optional.
