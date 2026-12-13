# Design Specification — Pet Store on Java 21 / Spring Boot / Spring Modulith

This document defines modules, flows, contracts, events and data for the requirements in `requirements.md`. Every
choice traces to an ADR (§15). Anything not covered here or in the ADRs is a "never assume" stop (CLAUDE.md).

## 1. Module map

Base package `com.example.petstore`. Each module has a public API package (its root package) and an `internal`
package. Controllers and templates live inside the module that owns them (ADR-0002).

```mermaid
flowchart LR
  customer --> signon
  customer --> catalog
  cart --> catalog
  order --> cart
  order --> customer
  catalog --> shared
  signon --> shared
  customer --> shared
  cart --> shared
  order --> shared
```

| Module | Owns (FRs) | Public API (root package) | Notes |
|---|---|---|---|
| `shared` | Locale, layout, errors, 404, UTF-8, landing (FR-14, 16, 17, 20, 69, 71–73) | `Money`, `Currencies`, `CurrentLocale`, `NotFoundException`, `ScreenPaths` (known screens), `CorrelationIdSupplier`, `NonceSource` | Also: `Clock` bean, global error handlers, correlation filter, layout fragments. No business logic. |
| `catalog` | Browse, search, paging, seed catalog (FR-01–12, 69, 70) | `CatalogService`, `CategoryView`, `ProductView`, `ItemView`, `Page<T>` | One query API for screens, cart and REST (ADR-0019). |
| `signon` | Sign-on and sign-off, cookie, protection, CSRF, sign-up step 1 (FR-21–34, 37–38) | `UserRegistration`, `PendingRegistration`, `SignedOn` (event), `SignOnUrls` | Owns the single `SecurityFilterChain` (ADR-0009–0011). The scaffold creates it permit-all with CSRF on; T-SIGNON adds login and protection. |
| `customer` | Account, sign-up step 2, profile locale, my-list and advice banner (FR-13, 18, 35–36, 39–48) | `CustomerService`, `CustomerView`, `ProfileView`, `AccountForm`, `ContactInfo`, `Address` | Listens to `SignedOn` to set the locale. Reads products for my-list through `CatalogService`. |
| `cart` | Session cart (FR-15, 49–57, 74) | `Cart` (session bean), `CartService`, `CartView`, `CartLine` (with `productId`, `categoryId` for `order`, ADR-0020 addendum 2026-12-06) | Prices are read from `catalog` at view time. |
| `order` | Checkout, order ID, hand-off (FR-25, 57–68) | `CheckoutService`, `OrderPlaced`, `PurchaseOrderOutbox`, `PlacedOrderDocument` | Contains the OPC adapter (ADR-0007). |

**Shared layout data.** The layout fragments in `shared` take their data from model attributes. Each owning module adds
its own with a module-local `@ControllerAdvice` + `@ModelAttribute`, so `shared` depends on no module:
- `catalog` adds `sidebarCategories`;
- `customer` adds `myList` and `adviceBanner` for a signed-on user with those preferences;
- `shared` adds `signedOn` (from Spring Security's `SecurityContextHolder`, the library, not the `signon` module) and
  the locale links.

**Avoiding cycles.**
- `signon` publishes `SignedOn`, and `customer` handles it synchronously to set the locale (FR-18), so `signon`
  never depends on `customer`.
- `order` clears the cart through a `TransactionSynchronization.afterCommit` callback on the `cart` API (FR-66,
  ADR-0020), so `cart` never depends on `order`.

## 2. URL catalog (HTML)
Context path `/petstore` (ADR-0027). "Auth" means sign-on is required (ADR-0010). POST requests always need the CSRF
token (ADR-0011).

| Path | Method | Module | View or result | Auth |
|---|---|---|---|---|
| `/`, `/index.jsp` | GET | shared | 302 → `main.screen` | |
| `main.screen` | GET | catalog | `main` (SVG image map, ADR-0025) | |
| `category.screen` `?category_id&start&count` | GET | catalog | `category` | |
| `product.screen` `?product_id&start&count` | GET | catalog | `product` | |
| `item.screen` `?item_id` | GET | catalog | `item` | |
| `search.screen` `?keywords&start&count` | GET | catalog | `search` | |
| `changelocale.do` `?locale` | GET | shared | 302 → referring known screen, else `main.screen` | |
| `signon.screen` | GET | signon | `signon` (sign-on + new-customer forms) | |
| `j_signon_check` | POST | signon | 302 → saved request, else `main.screen`; failure → `signon_error.screen` | |
| `signon_error.screen` | GET | signon | `signon_error` | |
| `signon_welcome.screen` | GET | signon | `main` content, title Welcome | Auth |
| `signoff.do` | POST | signon | `signoff` | |
| `createuser.do` | POST | signon | `create_customer` or re-rendered sign-up form | |
| `duplicate_account.screen` | GET | signon | `duplicate_account` | |
| `create_customer.screen` | GET | customer | `create_customer`; with no pending registration, 302 → `signon.screen` | |
| `createcustomer.do` | POST | customer | 302 → saved request or `main.screen` | |
| `customer.do` | GET | customer | `customer` (no action = view) | Auth |
| `customer.do` `action=update` | POST | customer | 302 → `customer.screen`, or re-rendered edit form | Auth |
| `customer.screen` | GET | customer | `customer` | Auth |
| `update_customer.screen` | GET | customer | `edit_customer` | Auth |
| `cart.do` | GET (no action; mapped with `params = "!action"`) | cart | `cart` | |
| `cart.do` `action=purchase&itemId` | POST | cart | 302 → `cart.screen`; unknown item → 404 | |
| `cart.do` `action=remove&itemId` | POST | cart | 302 → `cart.screen` | |
| `cart.do` `action=update&itemQuantity_<id>` | POST | cart | 302 → `cart.screen`, or `cart` with a field message | |
| `cart.screen` | GET | cart | `cart` | |
| `enter_order_information.screen` | GET | order | `enter_order_information` | Auth |
| `order.do` | POST | order | `order_complete`, `cart_empty_order_error`, or re-rendered form | Auth |
| `cart_empty_order_error.screen`, `general_error.screen` | GET | shared/order | the screen | |
| any other path | any | shared | localized 404 (FR-26, FR-73) | |

- GET on a POST-only action returns 405 (FR-34). A GET to `cart.do` with an `action` parameter matches no GET
  mapping and returns 405. Note for T-CART (owner decision 2026-12-05, contract review Q1): with a GET mapping
  restricted by `params = "!action"`, Spring MVC may answer 400 for such a request. T-CART must produce 405
  explicitly, for example with a GET mapping on `cart.do` with `params = "action"` that answers 405.
- CSRF is checked before routing: a POST without a valid token gets 403 on any path, known or not. A POST with a
  token to an unknown or nested path gets the localized 404 (FR-26, FR-73).
- Controllers map exact paths only, so nested paths never match a controller (FR-26).
- The known-screen list used by `changelocale.do` is `ScreenPaths`: the `*.screen` paths of this table.

## 3. Flows

**Browse and search** (FR-01–11)
```mermaid
sequenceDiagram
  actor U as Browser
  participant C as catalog controller
  participant S as CatalogService
  participant R as catalog repositories
  U->>C: GET category.screen?category_id=FISH&start=0&count=2
  C->>C: PageRequest.of(start,count) defaults 0/2, count<=50, bad input -> default
  C->>S: products(FISH, locale, page)
  S->>R: query by locale, order by name, LIMIT count+1 OFFSET start
  R-->>S: rows (none -> NotFoundException)
  S-->>C: Page<ProductView> hasNext
  C-->>U: category template (th:text only)
```

**Sign-on** (FR-21–29, FR-18)
```mermaid
sequenceDiagram
  actor U as Browser
  participant F as Security filter chain
  participant A as signon auth provider
  participant L as customer SignedOn listener
  U->>F: GET customer.screen (anonymous)
  F-->>U: signon.screen form by server-side forward (URL unchanged, request saved)
  U->>F: POST j_signon_check j_username j_password [j_remember_username] + CSRF
  F->>A: authenticate (BCrypt)
  alt valid
    F->>F: change session id
    F->>L: publish SignedOn(username) synchronously
    L->>L: CurrentLocale.set(profile.preferredLanguage)
    F-->>U: set or delete bp_signon, 302 saved request or main.screen
  else invalid
    F-->>U: 302 signon_error.screen
  end
```

**Sign-up** (FR-35–41)
```mermaid
sequenceDiagram
  actor U as Browser
  participant S as signon createuser.do
  participant P as PendingRegistration (session)
  participant C as customer createcustomer.do
  participant T as CustomerService (one tx)
  U->>S: POST createuser.do j_username j_password j_password_2
  S->>S: validate rules, username free
  alt invalid
    S-->>U: signon form with field error
  else taken
    S-->>U: duplicate_account.screen
  else ok
    S->>P: hold username + BCrypt hash (nothing saved)
    S-->>U: create_customer.screen
  end
  U->>C: POST createcustomer.do (contact, card, profile)
  C->>T: register(P, form)
  T->>T: insert signon_user + customer (unique PK)
  T-->>C: committed
  C->>C: SecurityContext = new principal, rotate session, publish SignedOn, clear P
  C-->>U: 302 saved request or main.screen
```

**Cart** (FR-49–57)
```mermaid
sequenceDiagram
  actor U as Browser
  participant C as cart controller
  participant K as Cart (session, LinkedHashMap itemId to qty)
  participant G as CatalogService
  U->>C: POST cart.do action=purchase itemId=EST-1
  C->>G: item(EST-1, locale) (missing -> 404, cart unchanged)
  C->>K: put(EST-1, 1)
  U->>C: GET cart.screen
  C->>K: lines in insertion order
  C->>G: item(id, locale) for each line
  G-->>C: views (missing in locale -> en_US text, not purchasable)
  C-->>U: lines, Money total over purchasable lines
```

**Checkout and hand-off** (FR-58–68)
```mermaid
sequenceDiagram
  actor U as Browser
  participant O as CheckoutService (@Transactional)
  participant K as CartService
  participant Q as order_id_seq
  participant E as Modulith event registry
  participant A as OPC adapter (listener)
  participant X as PurchaseOrderOutbox
  U->>O: POST order.do billTo _a shipTo _b
  O->>O: validate (re-render on error)
  O->>K: purchasable lines (none -> CartEmptyException -> cart_empty_order_error)
  O->>Q: nextval -> "1001"+n
  O->>E: publish OrderPlaced (same tx)
  O->>O: register afterCommit -> cart.clear()
  O-->>U: order_complete (orderId, email)
  E-)A: after commit, asynchronously: OrderPlaced
  A->>A: build PO 1.1 DOM, serialize UTF-8 with DOCTYPE
  A->>X: record(orderId, xml)
  A-->>E: completed
```
Any exception before commit rolls back. No event is stored, the cart is kept, and the global handler renders
`general_error` (FR-66). The sequence value is not reused, so an ID gap is possible (NFR-17). The listener runs in its
own transaction on another thread. If it fails, the user already has their confirmation and the publication stays
incomplete until it is resubmitted (NFR-18, ADR-0007 addendum).

**Account edit** (FR-42–48): `GET update_customer.screen` → the form bound from `CustomerView`, with the card number
empty and the masked hint → `POST customer.do action=update` → Bean Validation → on errors re-render with values,
otherwise `CustomerService.update` (an empty card number keeps the stored one) → `CurrentLocale.set(preferred)` →
302 `customer.screen`.

**Locale change** (FR-14–17): `GET changelocale.do?locale=ja_JP` → an unknown value becomes `en_US` →
`CurrentLocale.set` → redirect to `referring_screen` (parameter, else the `Referer` path **and query**) only if
the path is in `ScreenPaths` with the same context, else `main.screen`. The query string is kept, so the user returns
to the same page, e.g. `category.screen?category_id=FISH` (ADR-0018 addendum: FR-16 return). The cart is re-priced on next view because prices are never
stored in the cart.

**Errors** (FR-72–74): an exception goes to `@ControllerAdvice` (HTML) or `@RestControllerAdvice` (`/api/v1`), mapped
by the most specific type (§10). The correlation ID comes from the MDC.

## 4. REST contract (`/api/v1`, ADR-0004)

```yaml
openapi: 3.1.0
info: { title: Pet Store API, version: v1 }
servers: [ { url: /petstore/api/v1 } ]
components:
  schemas:
    Money: { type: object, required: [amount, currency],
             properties: { amount: { type: string, example: "16.50" }, currency: { type: string, example: USD } } }
    Error: { type: object, required: [status, error, correlationId],
             properties: { status: { type: integer }, error: { type: string }, correlationId: { type: string },
             fields: { type: object, additionalProperties: { type: string }, description: "field -> message key, on 400 only" } } }
    Page: { type: object, properties: { start: { type: integer }, count: { type: integer },
             hasNext: { type: boolean }, items: { type: array, items: {} } } }
    Item: { type: object, properties: { itemId: {type: string}, productId: {type: string}, categoryId: {type: string},
             productName: {type: string}, description: {type: string}, attributes: {type: array, items: {type: string}},
             image: {type: string}, listPrice: {$ref: '#/components/schemas/Money'}, unitCost: {$ref: '#/components/schemas/Money'} } }
    CartLine: { type: object, properties: { itemId: {type: string}, name: {type: string}, quantity: {type: integer},
             unitPrice: {$ref: '#/components/schemas/Money'}, purchasable: {type: boolean} } }
    Cart: { type: object, properties: { lines: {type: array, items: {$ref: '#/components/schemas/CartLine'}},
             count: {type: integer}, total: {$ref: '#/components/schemas/Money'} } }
    ContactInfo: { type: object, required: [familyName, givenName, street1, city, state, zip, phone],
             properties: { familyName: {type: string}, givenName: {type: string}, street1: {type: string},
             street2: {type: string}, city: {type: string}, state: {type: string}, zip: {type: string},
             country: {type: string}, phone: {type: string}, email: {type: string} } }
    Account: { type: object, required: [contact],
             properties: { contact: {$ref: '#/components/schemas/ContactInfo'},
             cardNumber: { type: string, description: "write: empty keeps stored; read: masked ****1234" },
             cardType: {type: string}, expiryMonth: {type: string}, expiryYear: {type: string},
             preferredLanguage: {type: string}, favoriteCategory: {type: string},
             myList: {type: boolean}, banner: {type: boolean} } }
  parameters:
    locale: { name: locale, in: query, schema: { type: string, enum: [en_US, ja_JP, zh_CN] } }
    start:  { name: start, in: query, schema: { type: integer, default: 0 } }
    count:  { name: count, in: query, schema: { type: integer, default: 2, maximum: 50 } }
paths:
  /csrf:                         { get: { summary: "{headerName, token} for X-CSRF-TOKEN" } }
  /categories:                   { get: { parameters: [locale, start, count], summary: "Page of categories (sidebar uses count=5)" } }
  /categories/{categoryId}/products: { get: { parameters: [locale, start, count], responses: { "200": {}, "404": {} } } }
  /products/{productId}/items:   { get: { parameters: [locale, start, count], responses: { "200": {}, "404": {} } } }
  /items/{itemId}:               { get: { parameters: [locale], responses: { "200": {}, "404": {} } } }
  /search:                       { get: { parameters: [locale, start, count, { name: keywords, in: query }] } }
  /cart:                         { get: { summary: Cart } }
  /cart/items:                   { post: { summary: "{itemId}; add with qty 1 (re-add resets)", responses: { "200": {}, "404": {} } } }
  /cart/items/{itemId}:
    patch:  { summary: "{quantity}; <=0 removes; >999 -> 400", responses: { "200": {}, "400": {} } }
    delete: { responses: { "200": {} } }
  /account:                      # auth
    get: { responses: { "200": {}, "401": {} } }
    put: { summary: "Body Account; same rules as the HTML form (§8)", responses: { "200": {}, "400": {}, "401": {} } }
  /orders:                       # auth
    post: { summary: "{billTo: ContactInfo, shipTo: ContactInfo}",
            responses: { "201": { description: "{orderId, email}" }, "400": {}, "401": {}, "409": { description: empty cart } } }
```
- All state-changing calls need `X-CSRF-TOKEN`. Sign-on is the HTML form, and the API shares the session.
- Validation errors return 400 with `Error` plus a `fields` map.
- Item, product or category not in the locale: 404.

## 5. Event catalog

| Event | Publisher → listener | When | Delivery |
|---|---|---|---|
| `order.OrderPlaced` | `OrderEvents.publish` from `CheckoutService` → `order.internal.OpcHandoffListener` (`@ApplicationModuleListener`) | Inside the checkout transaction | Stored in the JPA event publication registry; delivered asynchronously after commit in every profile; marked complete when the listener returns; incomplete ones are resubmitted on restart. Tests wait for the outbox (Scenario or Awaitility). Externalizable later (OOS-6). |
| `signon.SignedOn` | Sign-on success handler, sign-up → `customer.internal.ProfileLocaleListener` (`@EventListener`, synchronous) | After authentication, same request | In-process only; not stored. |

`OrderPlaced` (record; `toString` never prints the card number or addresses in full, NFR-13):
`orderId` (String `"1001"+n`), `userId`, `email`, `orderDate` (`LocalDate`), `locale` (`Locale`), `billTo` and
`shipTo` (`OrderContact`: familyName, givenName, street1, street2, city, state, zip, country, email, phone),
`card` (`OrderCard`: `maskedNumber` `****2334`, `type` `Duke Express`, `expiry` `10/2001`),
`lines` (`OrderLine`: categoryId, productId, itemId, lineNumber `"0"`…, quantity, unitPrice `Money`),
`total` (`Money`).

**PurchaseOrder 1.1 mapping** (FR-63, 65, 67, 68): the element order follows the DTD (`purchaseorder.md` §5).
`@locale` = `locale.toString()`; `OrderDate` = `yyyy-MM-dd`; `ShippingInfo` ← `shipTo`; `BillingInfo` ← `billTo`;
the second `StreetName` is written only if `street2` is non-empty; `TotalPrice`/`UnitPrice` =
`amount.toPlainString()`; a null becomes an empty element. DOCTYPE public ID
`-//Sun Microsystems, Inc. - J2EE Blueprints Group//DTD PurchaseOrder 1.1//EN`, system ID
`/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd`, UTF-8. The DTDs (PurchaseOrder,
ContactInfo, Address, CreditCard, LineItem 1.1) are copied with their Sun copyright header into
`app/src/main/resources/dtd/` (used by the adapter's self-check) and `app/src/test/resources/contract/dtd/`.

`PurchaseOrderOutbox` (port) and `PlacedOrderDocument` are defined in §13. `InMemoryPurchaseOrderOutbox` is the only
implementation. It is a stub for OPC and is cleared by the test reset.

## 6. Data model (Flyway, H2)

```mermaid
erDiagram
  category ||--o{ category_details : "per locale"
  category ||--o{ product : has
  product ||--o{ product_details : "per locale"
  product ||--o{ item : has
  item ||--o{ item_details : "per locale"
  signon_user ||--|| customer : "same id, no FK"
```

| Table | Module | Columns (key) |
|---|---|---|
| `category` / `category_details` | catalog | `catid` (PK) / `catid`, `locale`, `name`, `image`, `descn` (PK `catid, locale`) |
| `product` / `product_details` | catalog | `productid`, `catid` / `productid`, `locale`, `name`, `image`, `descn` |
| `item` / `item_details` | catalog | `itemid`, `productid` / `itemid`, `locale`, `listprice decimal(10,2)`, `unitcost decimal(10,2)`, `image`, `descn`, `attr1..attr5` |
| `signon_user` | signon | `username varchar(25)` PK, `password_hash varchar(100)` |
| `customer` | customer | `user_id varchar(25)` PK, `status`; contact `family_name`, `given_name`, `email`, `phone`; address `street1`, `street2`, `city`, `state`, `zip`, `country`; card `card_number_enc varbinary`, `card_type`, `card_expiry` (`MM/YY[YY]` text as legacy); profile `preferred_language`, `favorite_category`, `my_list` boolean, `banner` boolean |
| `order_id_seq` | order | sequence, start 1, increment 1, bigint |
| `event_publication` | order (Modulith) | Spring Modulith JPA schema |

- Legacy `char(n)` becomes `varchar(n)`. Table and column names match the legacy catalog tables, so the seed port is
  mechanical. The six one-to-one customer CMP tables are flattened into `customer` with JPA `@Embeddable`s
  (DC-9).
- Prices are stored at `decimal(10,2)` and read as `BigDecimal`, then scaled to the currency (JPY 0) by `Money`.
- **Locations:** `db/migration` (schema, every profile) and `db/seed` (SQL seed, `dev`/`test` only).
- **Versions** (one Flyway history; each module has its own range, assigned in build order, so a `dev` file database
  never sees a lower version arrive later):

  | Module | Schema | Seed (dev/test only) |
  |---|---|---|
  | shared | V1_x (none planned) | — |
  | catalog | V10_0 | V10_1 SQL: 5 categories, 16 products, 28 items; 15 + 48 + 83 detail rows |
  | cart | none (session only) | — |
  | signon | V30_0 | V30_1 Java `DemoUsers`: 4 users, BCrypt |
  | customer | V40_0 | V40_1 Java `DemoCustomers`: 4 customers, card numbers encrypted |
  | order | V50_0 (`order_id_seq`, `event_publication`) | — |

- **Seed ownership:** each module seeds only its own tables. The Java seed migrations are Spring beans annotated
  `@Profile({"dev","test"})`, because Boot passes every `JavaMigration` bean to Flyway whatever the locations are.
  They read the labeled demo values from `db/seed/demo-accounts.yml`.
- If a pre-release `dev` database fails validation, delete `./data/` (dev data is disposable).
- **Tests:** a JUnit extension runs Flyway `clean` + `migrate` before each contract and integration class and clears
  the outbox; `clean` is allowed only in `test` (ADR-0022).

## 7. Money, locale and display (ADR-0017 + addendum, ADR-0018)
- `Money(BigDecimal amount, Currency currency)`: the constructor scales to `currency.getDefaultFractionDigits()` with
  `HALF_EVEN`; `plus`, `times(int)`; `CartTotals.of(lines)` is the only total calculation (FR-57).
- `Currencies.forLocale`: en_US → USD, ja_JP → JPY, zh_CN → CNY.
- Display: `NumberFormat.getCurrencyInstance(locale)` with the currency set. Markup:
  `<span class="price" th:attr="data-amount=${m.amount.toPlainString()},data-currency=${m.currency}" th:text="${#money.format(m)}">`.
  Contract tests assert `data-amount` and `data-currency` only.
- `LocaleResolver`: session-based, default en_US, supported [en_US, ja_JP, zh_CN]; a `LocaleChangeInterceptor` is
  **not** used, because `?locale=` overrides for one request only (FR-17) through a request-scoped resolver wrapper.
- `MessageSource`: `messages`, `messages_ja_JP`, `messages_zh_CN`, UTF-8, `fallbackToSystemLocale=false`, so a missing
  ja/zh key shows the base (en_US) text. Strings new in this migration exist only in the base bundle (OOS-12).
- Bundles (T-BUNDLES, ADR-0003 addendum):
  - They are generated by `scripts/extract_bundles.py` from the legacy JSPs; do not edit them by hand.
  - Keys are `<screen>.<element>` (titles `<screen>.title`; fragments `banner`, `sidebar`, `footer`, `mylist`).
  - An **empty message means the element does not exist in that locale**: templates render such an element only
    when its message is non-empty (for example `th:if="${!#strings.isEmpty(#messages.msg('signoff.heading'))}"`).
    The allowed empties are listed in `app/src/test/resources/i18n/empty-keys.tsv`.
  - Templates use the English field order. Option values come from §8; the option labels in the bundles are the
    keys `<screen>.country.*`, `<screen>.state.*`, `<screen>.language.*` and `<screen>.category.*`.

## 8. Validation (ADR-0016 + addendum, ADR-0012 + addendum, ADR-0020)

| Form | Field rules |
|---|---|
| Sign-up step 1 (`createuser.do`) | `j_username` not blank, ≤25 chars, no `%` or `*`; `j_password` not blank, ≤25 chars; `j_password_2` equals `j_password`. A duplicate gives `duplicate_account.screen`. |
| Contact (account create/edit; order `_a` and `_b`) | Required: family name, given name, street 1, city, state, postal code, phone. Optional: street 2, country, email (email format checked when present). |
| Card (account create/edit) | Number: digits, spaces or dashes, 12–19 digits; on edit an empty field means keep. Type ∈ {Java(TM) Card, Duke Express, Meow Card} ∪ {stored}. Month ∈ 01–12 ∪ {stored}. Year ∈ 2001–2005 ∪ {stored}. |
| Profile | Language ∈ {en_US, ja_JP, zh_CN}; favourite category ∈ {BIRDS, CATS, DOGS, FISH, REPTILES}; my-list and banner booleans. |
| Cart update | Integer; ≤0 or non-numeric removes; >999 gives field message `cart.quantity.max`, line unchanged. |

- HTML form field names keep the legacy names (owner decision 2026-12-05, T-CT-CUSTOMER):
  - account create (`createcustomer.do`) and edit (`customer.do` `action=update`), from `P/docroot/create_customer.jsp`
    and `edit_customer.jsp`: `family_name_a`, `given_name_a`, `address_1_a`, `address_2_a`, `city_a`,
    `state_or_province_a`, `postal_code_a`, `country_a`, `email_a`, `telephone_number_a`, `credit_card_number`,
    `credit_card_type`, `credit_card_expiry_month`, `credit_card_expiry_year`, `language`, `favorite_category`,
    `mylist_on`, `banners_on`;
  - order (`order.do`), from `P/docroot/enter_order_information.jsp`: the same contact names with suffix `_a`
    (billing) and `_b` (shipping);
  - sign-up step 1 (`createuser.do`): `j_username`, `j_password`, `j_password_2`.
- Option lists: state {California, New York, Texas}. Country: account form {USA (United States), Canada, Japan,
  China}; order billing the same; order shipping without China.
- Message keys are `<form>.<field>.<rule>` (for example `contact.familyName.required`), English in the base bundle.
  Contract tests assert a field error by its English base-bundle text in en_US (owner decision 2026-12-05, contract
  review S3; ADR-0016 addendum).
  Trade-off accepted (owner, 2026-12-05): the tests read `messages.properties` itself, so a wording change in an
  implementation task moves the expected text, even after the suite is locked; the key stays the contract. These texts are new in the migration, so `messages.properties` is their only
  source; the tests cite the key.
  The keys in the base bundle (T-BUNDLES):
  - `signup.username.{required,size,chars}`, `signup.password.{required,size}`, `signup.password2.match`;
  - `contact.{familyName,givenName,street1,city,zip,phone}.required`, `contact.state.{required,invalid}`,
    `contact.country.invalid`, `contact.email.format`;
  - `card.number.{required,format}`, `card.type.invalid`, `card.expiryMonth.invalid`, `card.expiryYear.invalid`;
  - `profile.language.invalid`, `profile.favoriteCategory.invalid`;
  - `cart.quantity.max`.

  §10 adds `not_found.title`, `not_found.message` and `general_error.correlation_id` (`{0}` = the ID).
- The card-number pattern is a design value introduced by ADR-0016; legacy had none.

## 9. Security (ADR-0009–0014, 0026)
- One `SecurityFilterChain` in `signon.internal`:
  - form login: `loginPage("/signon.screen")`, `loginProcessingUrl("/j_signon_check")`, parameters `j_username` and
    `j_password`, failure URL `/signon_error.screen`;
  - an authentication entry point `LoginUrlAuthenticationEntryPoint("/signon.screen")` with `setUseForward(true)`,
    so the protected URL stays in the browser as in legacy (FR-24);
  - `HttpSessionRequestCache` with `setMatchingRequestParameterName(null)`, so the return redirect is the exact
    original URL with no `?continue` (FR-21, FR-24, FR-39);
  - `SavedRequestAwareAuthenticationSuccessHandler` with default target `/main.screen`;
  - session fixation `changeSessionId`;
  - CSRF on (cookie-less, session repository), with `X-CSRF-TOKEN` accepted.
- Authorization: `authenticated()` for `/customer.screen`, `/customer.do`, `/enter_order_information.screen`,
  `/signon_welcome.screen`, `/order.do`, `/update_customer.screen`, `/api/v1/account/**`, `/api/v1/orders/**`;
  everything else `permitAll`. `/api/**` gets a 401 JSON entry point instead of a redirect.
- Sign-off: `POST /signoff.do` → a custom handler invalidates the session, opens a new one with the saved locale (the
  cart bean is new) and renders `signoff`. Spring `logout()` is not used, because the session must be recreated.
- `bp_signon`: written by the success handler when `j_remember_username` is present (31 days, HttpOnly,
  SameSite=Lax, URL-encoded; Secure in prod), else deleted.
- Users: a `UserDetailsService` over `signon_user`; `BCryptPasswordEncoder`.
- Demo pre-fill: `petstore.demo-prefill` (default false); `dev`/`test` true with the demo values under
  `petstore.demo.*` in the profile YAML.
- prod: `server.servlet.session.cookie.secure=true`, HSTS on, `server.forward-headers-strategy=framework`.

## 10. Error mapping (ADR-0015)

| Exception (most specific first) | HTML | REST |
|---|---|---|
| `NotFoundException` (unknown ID or not in locale), `NoResourceFoundException` (unknown path) | 404 localized `not_found` | 404 `Error` |
| `HttpRequestMethodNotSupportedException` | 405 | 405 `Error` |
| `CartEmptyException` | `cart_empty_order_error` (200) | 409 `Error` |
| `DuplicateUsernameException` | `duplicate_account` (200) | 409 `Error` |
| `MethodArgumentNotValidException` / `BindException` | form re-render | 400 `Error` + `fields` |
| a Spring MVC client error (missing parameter, unsupported media type, type mismatch: `ErrorResponse` with a 4xx status, `TypeMismatchException`) | its own 4xx (400, 415, …), empty body | its own 4xx `Error` |
| any other `Exception` (including `OrderIdAllocationException`, `CatalogLookupException`) | 500 `general_error` with correlation ID | 500 `Error` |

Unknown paths raise `NoResourceFoundException` (Spring 6.1+) and reach the handler. The 404 page never includes the
requested path.
The `not_found` page uses the standard layout (banner, sidebar, footer) in the current locale, which is what makes it
"localized": its own `not_found.*` texts are new and exist only in the base bundle (§7, OOS-12). Owner decision
2026-12-05 (T-CT-SHARED).

As built (T-SHARED, 2026-12-05):
- Templates live in `templates/<module>/` and view names carry the folder, for example `shared/not_found`,
  `shared/general_error`; the layout is `shared/layout :: page(title, content)`. Pages call it with
  `th:replace="~{shared/layout :: page(~{::title}, ~{::section})}"`.
- Handler precedence: the shared HTML and REST advices have the **lowest** precedence (`RestExceptionHandler` just
  ahead of `HtmlExceptionHandler`). A module's own advice for its exceptions (`CartEmptyException`,
  `DuplicateUsernameException`) must be `@Order(Ordered.HIGHEST_PRECEDENCE)`, or the shared catch-all for `Exception`
  handles them first.
- Error pages are built in the handler, so a module's `@ModelAttribute` advice does not run for them. The shared handler
  adds `signedOn` and `localeLinks` itself; how `sidebarCategories` (catalog) reaches them is decided in T-CATALOG (see
  "As built (T-CATALOG)" below).
- `CurrentLocale` is an interface bean: `Locale get()` and `void set(String code)`; an unknown code stores `en_US`.
- `changelocale.do` also accepts a `referring_screen` parameter: a known screen name with an optional query, never a
  host or scheme; otherwise the `Referer` path and query.
- Direct `GET general_error.screen` shows the page with HTTP 200 and the current correlation ID; errors show it with 500.
- REST `fields` values are the constraint's message key, read from the violation's message template.

As built (T-CATALOG, 2026-12-05):
- Seed: `db/migration/V10_0__catalog_schema.sql` (every profile) and `db/seed/V10_1__catalog_seed.sql` (dev/test). The
  seed was generated once from the `<Catalog>` section of `Populate-UTF8.xml` (`xml:lang` `en-US` becomes `en_US`);
  5/16/28 rows and 15/48/83 detail rows. Category descriptions are null, as in legacy.
- Persistence: read-only JPA entities for the six tables, with `@IdClass(DetailKey)` for the `*_details` tables, behind the
  package-private `CatalogRepository` (JPQL; the keyword search is a Criteria fragment, `ItemSearchImpl`, one OR group per
  keyword with every value bound). `OffsetLimit` is a `Pageable` with any offset. Every service call is one read-only
  transaction.
- Ordering: categories and products by name, then ID; items and search results by item ID (legacy had no `ORDER BY`
  there, and paging needs a stable order).
- Paging: `PageParams` (default 0/2, count 1..50). A non-numeric or negative `start` gives 0. A non-numeric, zero or
  negative `count` gives 2. Previous links ask for `count=2`, next links for the number of items on the page, as legacy.
  `CatalogService` reads `count + 1` rows for `hasNext`. A listing with no rows is `NotFoundException` only when the
  parent (category or product) has no row in the locale; a start beyond the end of a known parent is an empty page.
- Search: `Keywords.parse` splits on whitespace, lower-cases with `Locale.ROOT`, removes duplicates and keeps the first 10.
  An empty query returns an empty page without a query.
- Sidebar on error pages (decided here, as §10 left it to T-CATALOG): `catalog.internal.SidebarAdvice` is the
  `@ModelAttribute` advice (strict: a catalog failure is a 500) and also stores the list as the request attribute
  `sidebarCategories`. Thymeleaf reads request attributes, so a 404 raised by a controller after the advice ran shows the
  sidebar. Not covered: an unknown path or a 405, where no controller ran, shows no sidebar.
- REST bodies: `PageBody` adds `count` to the domain `Page`; money is `{amount: "16.50", currency: "USD"}`. The `locale`
  parameter works through the shared one-request override.
- Home map: `catalog/main.html`, one inline SVG with five labeled links; the legacy sixth area (a second BIRDS region)
  is not reproduced.
  With the local-only `legacy-images` profile (ADR-0025 addendum 2026-12-06), the template instead renders the
  legacy image map: `images/splash.gif` with `<map name="petmap">` and its six areas (`P/docroot/main.jsp:44-70`). It
  switches on the model attribute `legacyImages`, which `shared.internal.LegacyImagesModelAdvice` adds only under
  `LegacyImagesConfig.PROFILE`.

As built (T-CUSTOMER, 2026-12-06):
- Card key: Base64 of 32 bytes, stored value `nonce(12) + ciphertext + tag(128 bit)` in `customer.card_number_enc` (ADR-0013
  addendum). `CardCipherConfig` fails startup in every profile on a missing or malformed key. `shared.internal` now has the
  production `NonceSource` (`SecureRandom`); the contract tests replace it with the fixed one.
- Public API of `customer`: `CustomerService` (`register`, `find`, `update`), `CustomerView`, `ProfileView`, `AccountForm`
  and a flat `ContactInfo` (the `Account`/`ContactInfo` shape of §4). There is no separate public `Address`. `AccountForm`
  is both the request and the response body of `/api/v1/account` (the card number is masked on read).
- Persistence: one flat `CustomerEntity` over the `customer` table (the "one table" of DC-9, without `@Embeddable`s), behind
  the package-private `CustomerRepository`. `register` saves the `signon_user` row through `UserRegistration` and the
  customer in one transaction, so a failure on either leaves neither.
- Validation: Bean Validation on `AccountForm`/`ContactInfo` for required fields, e-mail, language and category, then
  `AccountValidator` for the list rules. The stored-value rule (ADR-0016 addendum) also covers state and country, because
  the seed account `j2ee` has state `CA` and must be resubmittable unchanged (`AccountFixesContractTest`). Errors map a
  field path to a message key; the REST path throws them as a `BindException` (400 with `fields`).
- Screens: one form fragment, `customer/account_form`, serves create and edit with the bundle prefix of the screen. The
  card number is never put back into a form after a failed submit, and the edit form shows the masked number as text.
  `customer.screen` shows the language and category lists disabled with every option, as legacy did.
- `createuser.do` now renders `customer/create_customer` itself (the forward is gone); `customer.internal.SignUpFormAdvice`
  gives `signon` controllers its model. `create_customer.screen` and `createcustomer.do` with no pending registration
  answer 302 `signon.screen`. A name taken between the two steps shows `duplicate_account` and clears the pending
  registration; there is no REST sign-up, so the 409 mapping of §10 has no REST path yet.
- After step 2 the new user is signed on by `NewUserSignOn` (same `UserDetailsService` as form login, new session ID,
  `SignedOn` published, pending cleared) and returned to the saved request through the `RequestCache` bean that
  `signon.internal.SecurityConfig` now exposes.
- My list and banner: `ProfileLayoutAdvice` adds `myList` (first 10 products of the favourite category in the page's
  locale, as `mylist.jsp` and its `ja`/`zh` copies) and `adviceBanner` (`BannerHelper` mapping). The layout renders both.
- The web classes take their service beans through `ObjectProvider`, as `signon` does, so the earlier `@WebMvcTest` slices
  still load without stubs for this module.
- Limits kept open: text fields have no length rule beyond the 255-character columns; a longer value is a 500 with a
  correlation ID, as any database failure (follow-up, not in scope).

As built (T-ORDER, 2026-12-06):
- Public API of `order`: `CheckoutService.checkout(userId, billTo, shipTo)` returning `PlacedOrder(orderId, email)`, and the
  exceptions `CartEmptyException` and `OrderIdAllocationException`. Billing and shipping use the flat `customer.ContactInfo`.
  `CartLine` gained `productId` and `categoryId` for the order lines (ADR-0020 addendum).
- `DefaultCheckoutService` (`@Transactional`) reads the cart, checks for purchasable lines, then allocates the ID, publishes
  `OrderPlaced` and registers the `afterCommit` cart clear. Lines are numbered `"0"`… over the purchasable lines only.
  `OrderPlaced.locale` is the session locale; `orderDate` is `LocalDate.now(clock)` (zone `petstore.time-zone`).
- `V50_0__order_schema.sql`: `order_id_seq` and `event_publication` with the columns of `JpaEventPublication`. `serialized_event`
  is `VARCHAR(100000)`, not the reference script's 4000, because the JSON grows with the number of lines.
- `OpcHandoffListener` (`@ApplicationModuleListener`, `@EnableAsync` in `OrderAsyncConfig`) writes the document through
  `PurchaseOrderXml`: build a DOM, serialize with the DOCTYPE, then parse with the DTD (classpath copies in
  `src/main/resources/dtd/`, a whitelist of five system IDs, no declared entities, external general entities off). A failure
  leaves the publication incomplete; `spring.modulith.events.republish-outstanding-events-on-restart=true` resubmits at start.
- Order form: `OrderFormValidator` applies the §8 contact rules to both blocks, then the lists: state one of three; country one
  of four (billing) or three (shipping). Unlike the account forms, no stored value outside a list is accepted or added as an
  option. The legacy codes `CA`, `NY`, `TX` select their option (so `j2ee` shows California); any other stored value leaves an
  empty selected option, so nothing is chosen silently and a required field then needs a choice (ADR-0016 addendum).
- XML text: characters XML 1.0 cannot carry (control characters, lone surrogates, U+FFFE/U+FFFF) are dropped when the document is
  written, so a stored order can never fail the DTD check (ADR-0007 addendum).
- Accepted (owner, 2026-12-06): the stored `OrderPlaced` JSON in `event_publication` holds both addresses, the e-mail and the
  phone in plaintext, and completed publications are not purged (OOS follow-up: retention); the five legacy DTDs are copied
  into `app/src/main/resources/dtd/` with their Sun copyright header (design-spec §5).
- REST: `POST /api/v1/orders` validates with the same class: 201 `{orderId, email}`, 400 `fields` via `BindException`, 409 for an
  empty cart (body built in `OrderApiController`, because the shared handler cannot depend on `order`).
- `DefaultCatalogService` is `noRollbackFor = NotFoundException`: the cart handles that exception inside the checkout
  transaction, which it would otherwise mark rollback-only.
- Limit: Hibernate's `EntityPrinter` prints entities at DEBUG, and the stored `OrderPlaced` JSON holds both addresses. Keep
  `org.hibernate` at INFO outside local debugging (NFR-13).

## 11. Configuration (`application.yml`)

| Key | Default | dev | test | prod |
|---|---|---|---|---|
| `spring.profiles.default` | `dev` (ADR-0028) | | | |
| `server.servlet.context-path` | `/petstore` | | | |
| `server.servlet.session.timeout` | `15m` | | | |
| `server.servlet.encoding.charset` / `force` | `UTF-8` / `true` | | | |
| `petstore.locales` / `petstore.default-locale` | `en_US,ja_JP,zh_CN` / `en_US` | | | |
| `petstore.time-zone` | `UTC` | | | |
| `petstore.card-key` | `${PETSTORE_CARD_KEY}` | labeled demo key | labeled demo key | env only, fail if missing |
| `petstore.demo-prefill` | `false` | `true` | `true` | `false` |
| `spring.datasource.url` | — | H2 file `./data/petstore` | H2 mem | `${PETSTORE_DB_URL}` |
| `spring.flyway.locations` | `classpath:db/migration` | + `classpath:db/seed` | + `classpath:db/seed` | default |
| `spring.flyway.clean-disabled` | `true` | | `false` | |
| `spring.jpa.open-in-view` | `false` | | | |
| `spring.modulith.events.republish-outstanding-events-on-restart` | `true` | | | |

- **No profile set** (ADR-0028): `spring.profiles.default: dev`, so the app runs as `dev`.
  `shared.internal.DemoProfileWarning` then logs one WARN line: demo catalog, demo accounts and demo card key; use
  `--spring.profiles.active=prod` in production. Any explicit profile turns the default off.

- **Local demo profile `legacy-images`** (ADR-0025 addendum; `application-legacy-images.yml`). It is not one of the
  environment profiles above; add it to `dev`: `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,legacy-images`.
  - `petstore.legacy-images-dir`, default
    `${PETSTORE_LEGACY_IMAGES_DIR:../legacy/petstore1.3.1_02/src/apps/petstore/src/docroot/images}`, relative to
    the working directory (`app/`).
  - `shared.internal.LegacyImagesConfig` (`@Profile("legacy-images & dev & !prod")`: only together with `dev`) serves `/images/**` from that
    folder first, then from `classpath:/static/images/`.
  - Startup fails if the folder does not exist, and a WARN line names the folder.
  - `shared.internal.LegacyImagesModelAdvice` (same profile, `LegacyImagesConfig.PROFILE`) adds the model attribute
    `legacyImages = true`, so `main.screen` renders the legacy image map instead of the SVG (ADR-0025 addendum
    2026-12-06).
- The card key is standard Base64 of exactly 32 bytes (AES-256); anything else, or a missing key, stops startup
  (owner decision 2026-12-06, ADR-0013 addendum). The labeled demo key is in `application-dev.yml` and
  `application-test.yml`; `prod` reads `PETSTORE_CARD_KEY` only.
- The demo card key and the demo account values live only in `application-dev.yml`, `application-test.yml` and
  `db/seed/demo-accounts.yml`. Each is labeled demo, and these files are on the Gitleaks allowlist (`.gitleaks.toml`).
- The prod context-load test supplies `PETSTORE_CARD_KEY` and `PETSTORE_DB_URL` (an H2 in-memory URL) as test
  environment values.

## 12. Allowed dependencies (ADR-0001 + addendum: nothing else without a stop)
- Spring Boot parent **3.5.x** (newest 3.5 patch at scaffold; versions recorded in the plan of record). Jackson 2
  comes with it.
- Starters: `spring-boot-starter-web`, `-thymeleaf`, `-security`, `-data-jpa`, `-validation`.
- `com.h2database:h2` (runtime).
- `org.flywaydb:flyway-core` (Boot-managed). A separate Flyway H2 module is added only if the managed Flyway
  version needs one; this is checked at scaffold and recorded.
- Spring Modulith 1.4.x BOM: `spring-modulith-starter-core`, `spring-modulith-starter-jpa`; test:
  `spring-modulith-starter-test` (it brings Awaitility, which the tests may use directly).
- Test: `spring-boot-starter-test` (JUnit 5, AssertJ, Mockito, JsonPath), `spring-security-test`.
- Profile `e2e`: `com.microsoft.playwright:playwright`.
- Plugins: `maven-compiler-plugin` (`-Xlint:all -Werror`), `spotless-maven-plugin` (google-java-format),
  `jacoco-maven-plugin` (80/70 gate, enforcement switched on in T-SHARED), `maven-surefire-plugin` and
  `maven-failsafe-plugin`.
- JDK only: `javax.crypto` (AES-GCM), JAXP (XML), `java.text.NumberFormat`.
- **Not used:** `thymeleaf-extras-springsecurity6` (the banner uses the `signedOn` model attribute, §1),
  `spring-modulith-docs`, Lombok, any other test library. `spring-modulith-docs` does arrive on the **test**
  classpath as a transitive dependency of the allowed `spring-modulith-starter-test`. It is accepted there and stays
  unused: no code or test calls its API (owner decision 2026-12-05, T-SCAFFOLD review).

## 13. Test design (ADR-0022 and addenda)

### Layout and support
- Tests live in `app/src/test/java/com/example/petstore/contract/<slice>/…ContractTest.java`. Fixtures (DTDs,
  expected XML values, legacy text tables per locale) live in `app/src/test/resources/contract/`.
- Legacy text tables: `contract/text/{en_US,ja_JP,zh_CN}.tsv`, UTF-8, with a tab-separated header row (`key`, `text`, `source`). Each row is a
  text the locale's legacy screen shows (`<screen>.<element>` key, whitespace collapsed as rendered,
  `P/docroot/<file>:<line>` source). The tables are generated from the legacy files by `scripts/extract_bundles.py`,
  not from the bundles (ADR-0003 addendum).
- `contract/support/` (written in T-CT-BASE only) holds:
  - `ContractTestBase`: `@SpringBootTest`, MockMvc, the `test` profile, and the Flyway reset extension (which also
    clears the outbox);
  - `FixedTestBeans`: `Clock` fixed at `2026-01-15T10:00:00Z` in zone UTC, a fixed `NonceSource`, and
    `CorrelationIdSupplier` returning `test-correlation-id`;
  - helpers for `data-amount`/`data-currency`, the CSRF token, and waiting for the outbox.
  - As built (T-CT-BASE): `ContractTestBase` takes `MockMvc` through its constructor and offers `get`/`post`
    builders that add the `/petstore` context path (MockMvc ignores `server.servlet.context-path`). The reset is
    `FlywayResetExtension`: before every top-level `@SpringBootTest` class whose context has the `test` profile,
    contract or not, Flyway `clean` + `migrate`, then `PurchaseOrderOutbox.clear()` if that bean exists. It is
    registered globally by JUnit extension autodetection (`META-INF/services`, limited by
    `junit.jupiter.extensions.autodetection.include` to that class). Helpers: `Prices`/`Price`, `Csrf`
    (hidden `_csrf` input; `X-CSRF-TOKEN`), `OutboxAwait` (Awaitility; `documents`, `staysEmpty`). HTML is read
    with the JDK only. The fixed `NonceSource` returns bytes `0, 1, 2, …`. Their unit tests live in
    `com.example.petstore.testsupport`, because any test under `contract` must carry contract tags.
  - Addendum (owner decision 2026-12-05, T-CT-CATALOG): shared page helpers also live in `contract/support/`:
    `LegacyText` (rows of `contract/text/<locale>.tsv` by key or screen prefix) and `Pages` (`text` with references
    decoded and whitespace collapsed, `<a href>` links with decoded parameters, `<form>` method/action/fields,
    `body` as UTF-8, `options`/`selected` of a `<select>`, `utf8Html` for FR-20). Unit tests:
    `testsupport/PageHelpersTests`, `PageSelectTests`, `PageUtf8Tests`.
  - Contract review addendum (2026-12-05): `BaseMessages` reads the English base bundle for the new field-error texts
    only (ADR-0016 addendum); `OutboxAwait.document(outbox, orderId)` and `staysAt(outbox, count, period)`, because
    methods of a class share the outbox and run in random order (each test reads its own order by ID and compares
    "nothing handed off" with the count before the action); `FlywayResetExtension` waits (up to 10 s) until the
    Modulith `EventPublicationRegistry` has no incomplete publication before it cleans, when the context has an
    outbox, and fails if hand-offs stay incomplete. Unit tests: `BaseMessagesTests`, `OutboxAwaitByIdTests`,
    `FlywayResetWaitTests`. The failure message names the test class and each stuck publication (ID, event type name,
    target identifier; never the event's contents). A slice may add a package-private abstract base
    (e.g. `contract/catalog/CatalogContract`) for browser-like steps; the tag meta-test skips abstract classes.
  - DTD fixtures: `contract/dtd/{PurchaseOrder,ContactInfo,Address,CreditCard,LineItem}.dtd`, byte copies of
    `legacy/petstore1.3.1_02/src/components/<component>/src/com/sun/j2ee/blueprints/<component>/rsrc/schemas/`.

### Tags and names
- Each test carries exactly one of `parity` or `deviation` and exactly one slice tag.
- The slice tag is the **latest slice, in build order, that the test needs**. Build order: `shared` → `catalog` →
  `cart` → `signon` → `customer` → `order`.
- Display names:
  - parity: `[FR-nn] …`;
  - deviation: `[FR-nn][ADR-nnnn] …`;
  - REST on a parity FR: `[FR-nn][ADR-0004] …`;
  - REST on a deviation FR: `[FR-nn][ADR-row][ADR-0004] …`.

  All REST tests are tagged `deviation`.
- **Pending gate:** the pom property `contract.pending` (Surefire/Failsafe `excludedGroups`) starts as
  `shared,catalog,cart,signon,customer,order`. It only shrinks: each slice task removes its own tag.
- **E2E:** journeys live in package `contract.e2e` (tag `order`). The default build excludes the package from test
  compilation (`maven-compiler-plugin` `testExcludes`) and from Surefire/Failsafe; the `e2e` profile compiles it and
  Failsafe includes it only there (ADR-0022 addendum, T-CT-ORDER). Journeys extend `contract/e2e/JourneyContract`
  (random port, Playwright headless Chromium).
- **Tag meta-test:** a unit test in `com.example.petstore.testsupport` (`ContractTagMetaTests` with
  `ContractTagRules`) enforces the tag and name rules.
  It also requires a contract `@TestFactory` to return only `DynamicTest`s, no `DynamicContainer` (ADR-0022
  addendum, S5 probe).
  `equivalence_matrix.py` reads parity vs deviation from the `[ADR-…]` prefix, and the FR → slice map below to
  report slices that are still pending.
- **Display names in the JUnit XML:** Surefire and Failsafe use `JUnit5Xml30StatelessReporter` with
  `usePhrasedTestCaseMethodName=true`, so the XML test name is the display name (ADR-0022 addendum).
- **Report outcomes:** an FR whose slices are all pending is "Pending". An FR with some slices pending is judged
  on the tests that ran, with a "pending: …" note. A test whose ADR prefix does not fit its row makes the row
  "Fail (ADR prefix)". The scripts' own tests: `.venv/bin/python3 -m unittest discover -s scripts -v`, using the Pillow venv from the README (fixtures in
  `scripts/testdata/`).

### FR → slice map (latest slice needed; T-CT tasks follow it)
| Slice | FRs (test parts in brackets when an FR is split across slices) |
|---|---|
| `shared` | FR-16, FR-20 [error pages], FR-71, FR-73 |
| `catalog` | FR-01–12, FR-14, FR-17, FR-19 [catalog screens], FR-20 [catalog screens], FR-69, FR-70, FR-72, FR-75 [catalog, search] |
| `cart` | FR-15, FR-19 [cart screen], FR-20 [cart screen], FR-34 [cart actions], FR-49–51, FR-53–56, FR-57 [cart total], FR-74, FR-75 [cart] |
| `signon` | FR-19 [sign-on screens], FR-20 [sign-on screens], FR-21–23, FR-24 [`signon_welcome.screen`], FR-26–30, FR-31 [sign-on form], FR-32, FR-33, FR-34 [`signoff.do`], FR-37, FR-38, FR-52, FR-75 [csrf] |
| `customer` | FR-13, FR-18, FR-19 [account screens], FR-20 [account screens], FR-24 [`customer.screen`, `customer.do`], FR-25 [`update_customer.screen`], FR-31 [create-customer form], FR-35, FR-36, FR-39–48, FR-75 [account] |
| `order` | FR-19 [checkout screens], FR-20 [checkout screens], FR-24 [`enter_order_information.screen`], FR-25 [`order.do`], FR-56 [empty checkout], FR-57 [order and XML total], FR-58–68, FR-75 [orders], E2E journeys |

### Contract surface (created by T-SCAFFOLD as signatures; method bodies throw `UnsupportedOperationException` until their slice)
```java
// com.example.petstore.shared
public record Money(BigDecimal amount, Currency currency) {
  public static Money of(String amount, String currencyCode);
  public Money plus(Money other);
  public Money times(int quantity);
}
public interface NonceSource { byte[] next(int length); }
public interface CorrelationIdSupplier { String get(); }

// com.example.petstore.catalog
public record Page<T>(List<T> items, int start, boolean hasNext) {}
public record CategoryView(String id, String name, String image, String description) {}
public record ProductView(String id, String categoryId, String name, String image, String description) {}
public record ItemView(String itemId, String productId, String categoryId, String productName, String description,
    String image, List<String> attributes, Money listPrice, Money unitCost) {}
public interface CatalogService {
  Page<CategoryView> categories(Locale locale, int start, int count);
  Page<ProductView> products(String categoryId, Locale locale, int start, int count);
  Page<ItemView> items(String productId, Locale locale, int start, int count);
  ItemView item(String itemId, Locale locale);          // NotFoundException if no row in locale
  Page<ItemView> search(String keywords, Locale locale, int start, int count);
}

// com.example.petstore.signon
public interface UserRegistration { void register(String username, String passwordHash); }

// com.example.petstore.order
public record OrderPlaced(String orderId, String userId, String email, LocalDate orderDate, Locale locale,
    OrderContact billTo, OrderContact shipTo, OrderCard card, List<OrderLine> lines, Money total) {}
public record OrderContact(String familyName, String givenName, String street1, String street2, String city,
    String state, String zip, String country, String email, String phone) {}   // toString redacted
public record OrderCard(String maskedNumber, String type, String expiry) {}
public record OrderLine(String categoryId, String productId, String itemId, String lineNumber, int quantity,
    Money unitPrice) {}
public record PlacedOrderDocument(String orderId, String xml) {}               // toString omits xml
public interface PurchaseOrderOutbox {
  void record(String orderId, String xml);
  List<PlacedOrderDocument> all();
  void clear();
}
public interface OrderIdAllocator { String next(); }                          // "1001" + nextval
public interface OrderEvents { void publish(OrderPlaced event); }
```
`NotFoundException` is `com.example.petstore.shared.NotFoundException extends RuntimeException`.

### Failure seams (the only beans a contract test may replace, with `@MockitoSpyBean`)
| Seam | Used by | Injected failure |
|---|---|---|
| `signon.UserRegistration` | FR-41 | `register` throws `DataAccessResourceFailureException` during `createcustomer.do` |
| `order.OrderIdAllocator` | FR-66 | `next` throws `DataAccessResourceFailureException` |
| `order.OrderEvents` | FR-64, FR-66 | `publish` calls the real method, then throws `IllegalStateException` (rollback after publication) |
| `catalog.CatalogService` | FR-72, FR-74 | `categories` throws `IllegalStateException` while rendering `main.screen` (FR-72); `item` throws during `cart.screen` (FR-74) |

## 14. MongoDB mapping (spike only, ADR-0024)
On the spike branch (ADR-0024), a `mongo` Spring profile gives the `catalog` repositories a MongoDB implementation
behind the same `catalog.internal` repository interfaces. Nothing changes on the main branch.

| Collection | Document | Indexes |
|---|---|---|
| `categories` | `{_id: "FISH", details: {en_US: {name, image, descn}, ja_JP: {…}, zh_CN: {…}}}` | `_id` |
| `products` | `{_id: "FI-SW-01", categoryId, details: {<locale>: {name, image, descn}}}` | `categoryId`; `details.<locale>.name` per locale |
| `items` | `{_id: "EST-1", productId, categoryId, details: {<locale>: {listPrice: Decimal128, unitCost: Decimal128, image, descn, attrs: [..5]}}}` | `productId`; `categoryId` |

- "No row in locale" = the `details.<locale>` key is absent (FR-11).
- Ordering by name uses `details.<locale>.name`.
- Paging uses `skip`/`limit` with `count+1`.
- Search uses `$regex` with the `i` (case-insensitive) option on `details.<locale>.name`, `categoryId` and
  `details.<locale>.descn`. The keyword is regex-quoted, except that `%` maps to `.*` and `_` to `.` (FR-06, FR-07).
- `Decimal128` ↔ `BigDecimal` converters keep the scale.
- Search follows H2 `LIKE` as Hibernate sends it (`escape ''`): there is no escape character, so `\` is literal
  (ADR-0024 addendum 2026-12-07). No keywords match nothing. The product name comes from
  `products` (item reads look the product up; search uses `$lookup`). An item is visible in a locale only if its
  product has details in that locale.
- Implementation: `MongoCatalogRepository` (`@Primary @Profile("mongo")`) implements the existing `CatalogRepository`
  with `MongoTemplate`. MongoDB auto-configuration is excluded outside the `mongo` profile.
- Seed: `db/mongo/catalog-seed.json` (MongoDB Extended JSON), generated once from `V10_1` by
  `scripts/make_mongo_seed.py` and committed. A drift test in the default build compares it with the H2 tables. A
  Flyway `afterMigrate` callback (`mongo` with `dev` or `test`) drops the collections, reloads them and creates the
  indexes. The Flyway reset before each test class therefore resets MongoDB too.
- Testcontainers MongoDB (`mongo:8.0`) on the spike branch only: a test-scope `ContextCustomizerFactory` adds the
  container to contexts where `mongo` is active. `./mvnw verify -Pmongo` runs the `catalog` contract slice and the
  `mongo`-tagged tests with `spring.profiles.include=mongo`. The default build needs no Docker.
- No `orderHistory` collection (owner decision 2026-12-06, ADR-0024 addendum).

### 14.1 Account data and the order-ID counter (T-MONGO-EXT, ADR-0024 addendum 2026-12-07)
| Collection | Document | Replaces |
|---|---|---|
| `signonUsers` | `{_id: username, passwordHash}` | `signon_user` |
| `customers` | `{_id: userId, status, familyName, givenName, email, phone, street1, street2, city, state, zip, country, cardNumberEnc: Binary, cardType, cardExpiry, preferredLanguage, favoriteCategory, myList: bool, banner: bool}` | `customer` |
| `counters` | `{_id: "orderId", value: long}` | `order_id_seq` |

- The event registry is the `event_publication` collection (`spring-modulith-starter-mongodb`; T-MONGO-NOH2,
  ADR-0024 addendum "H2-free `mongo` profile"). On `mongo` no DataSource, JPA, Flyway or H2 starts: those
  auto-configurations are excluded in `application-mongo.yml`, and the H2-only beans are `!mongo`.
- Implementations, all `@Primary @Profile("mongo")`:
  - `signon.internal.MongoSignonUsers` implements `SignonUsers`;
  - `order.internal.MongoOrderIdAllocator` implements `OrderIdAllocator`;
  - `customer.internal.MongoCustomerStore` implements the new `CustomerStore` (`insert`, `find`, `save`).
    `JpaCustomerStore` is the default implementation over `CustomerRepository`.
- `CustomerEntity` keeps the rules (`create`, `apply`, `toView`). `CustomerRecord` is its plain copy for MongoDB
  (`toRecord`/`fromRecord`), and its `toString` hides the card number.
- Transactions:
  - `shared.AccountTransactions.MANAGER` = `"accountTransactionManager"`, used by `DefaultUserRegistration` and
    `DefaultCustomerService`.
  - It is an alias of `transactionManager` in every profile: the JPA manager outside `mongo`, and on `mongo` the
    only manager, a `MongoTransactionManager`. Checkout and catalog reads then also run in MongoDB transactions.
  - The counter is never in a MongoDB transaction, so an ID is not given back on rollback (NFR-17).
  - A hand-edited counter may be an Int32 or a whole double; both are read as the next value. Anything else is
    `OrderIdAllocationException`.
- Seed and reset: the modules' Flyway `Callback` beans on `mongo & (dev | test)`, fired without a database.
  `afterClean` drops the module's collections, and `shared.internal.MongoEventPublicationResetCallback` empties
  `event_publication`. `afterMigrate` reloads the catalog and inserts the missing demo users and customers from
  `db/seed/demo-accounts.yml`.
  - On `mongo & dev`, `shared.internal.MongoDemoDataRunner` (a `SmartInitializingSingleton`) fires the
    `afterMigrate` callbacks once all beans exist and before the web server starts, as Flyway did.
  - `prod,mongo` has no seeding and is not supported by the spike.
  - On `test & mongo`, a test-only `Flyway` subclass (test sources, `shared.internal`) fires `afterClean` on
    `clean()` and `afterMigrate` on `migrate()`, so the locked `FlywayResetExtension` resets MongoDB unchanged.
- `./mvnw verify -Pmongo` runs every slice's contract tests (`shared`, `catalog`, `cart`, `signon`, `customer`,
  `order`) and the `mongo`-tagged tests. The `e2e` browser journeys are not included (`skipITs`); they run only
  under `-Pe2e`, on H2. MongoDB must be a replica set (Testcontainers' is; the README shows the
  `docker run`). On `mongo` every transaction is a MongoDB one, including Modulith's startup lookup of unfinished
  publications, so the app does not start on a standalone MongoDB.

## 15. Design choices

| DC | Choice | ADR |
|---|---|---|
| DC-1 | Java 21, Spring Boot 3.5.x pinned at scaffold, rewrite not port | [0001](adr/0001-platform-and-dependency-baseline.md) |
| DC-2 | Five slices + `shared`; controllers inside modules | [0002](adr/0002-module-boundaries.md) |
| DC-3 | Thymeleaf on legacy URLs; one template set + bundles | [0003](adr/0003-ui-thymeleaf-legacy-urls-bundles.md) |
| DC-4 | `/api/v1` JSON mirroring the slices, same session and CSRF | [0004](adr/0004-rest-api.md) |
| DC-5 | H2 + Spring Data JPA + Flyway; seed in a dev/test location | [0005](adr/0005-persistence-h2-jpa-flyway.md) |
| DC-6 | `order_id_seq`, ID `"1001"+n`, empty-cart check first | [0006](adr/0006-order-id-sequence.md) |
| DC-7 | `OrderPlaced` + JPA publication registry, async listener in every profile; PO 1.1 XML at the edge; in-memory outbox stub | [0007](adr/0007-order-handoff-modulith-event.md) |
| DC-8 | Dummy card kept, fields fixed, number masked | [0008](adr/0008-dummy-card-on-orders.md) |
| DC-9 | Customer tree flattened into one `customer` table with embeddables (no behavior change; the 1:1 CMP chain has no independent identity) | [0005](adr/0005-persistence-h2-jpa-flyway.md) |
| DC-10 | Spring Security form login on legacy URLs; atomic sign-up; `SignedOn` event | [0009](adr/0009-authentication-and-sign-up.md) |
| DC-11 | Protected paths = legacy 4 + `order.do`, `update_customer.screen`; exact-path matching | [0010](adr/0010-protected-pages-and-path-matching.md) |
| DC-12 | CSRF everywhere; cart actions and sign-off POST-only | [0011](adr/0011-csrf-and-post-for-state-changes.md) |
| DC-13 | BCrypt; all registration rule failures re-render the form | [0012](adr/0012-password-hashing-and-registration-rules.md) |
| DC-14 | AES-GCM JPA converter, key from env; masked display | [0013](adr/0013-card-data-encrypted-and-masked.md) |
| DC-15 | `bp_signon` hardened; prod profile hardening; no secrets | [0014](adr/0014-transport-cookies-secrets-logging.md) |
| DC-16 | Global handlers, correlation ID, localized 404 and general error | [0015](adr/0015-error-handling-and-logging.md) |
| DC-17 | Bean Validation; unified option lists with the stored-value rule | [0016](adr/0016-server-side-form-validation.md) |
| DC-18 | `Money` per-currency scale, HALF_EVEN; tests assert `data-amount`/`data-currency` | [0017](adr/0017-money-bigdecimal-per-currency-scale.md) |
| DC-19 | Session `LocaleResolver`, allow-listed return screen; not-in-locale → 404 | [0018](adr/0018-locale-selection-and-catalog-gaps.md) |
| DC-20 | LIMIT/OFFSET paging, count ≤50, lower-cased keywords, ≤10 keywords, no cache | [0019](adr/0019-catalog-browse-search-paging.md) |
| DC-21 | Session cart as `LinkedHashMap`, ≤999, missing-locale line not purchasable, clear after commit | [0020](adr/0020-cart-behavior.md) |
| DC-22 | Spotless google-java-format, `-Xlint:all -Werror` | [0021](adr/0021-coding-standard.md) |
| DC-23 | Contract tags parity/deviation + latest slice; shrink-only pending list; failure seams; FR vs NFR rows; Playwright `e2e` | [0022](adr/0022-test-strategy.md) |
| DC-24 | Minimal GitHub Actions + Gitleaks | [0023](adr/0023-ci-scope.md) |
| DC-25 | MongoDB only as a catalog spike on a branch | [0024](adr/0024-mongodb-branch-spike.md) |
| DC-26 | Labeled placeholder GIFs at legacy paths; SVG home map (legacy image map only with `legacy-images`) | [0025](adr/0025-placeholder-images.md) |
| DC-27 | Demo pre-fill behind `petstore.demo-prefill` | [0026](adr/0026-demo-credential-prefill.md) |
| DC-28 | Context path `/petstore`; `/` → `main.screen` | [0027](adr/0027-context-root-and-landing.md) |
