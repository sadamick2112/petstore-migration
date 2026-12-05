# Design Specification — Pet Store on Java 21 / Spring Boot / Spring Modulith

This document defines modules, flows, contracts, events and data for the requirements in `requirements.md`. Every
choice traces to an ADR (§15). Anything not covered here or in the ADRs is a "never assume" stop (CLAUDE.md).

## 1. Module map

Base package `com.example.petstore`. Each module has a public API package (its root package) and an `internal`
package. Controllers and templates live inside the module that owns them (ADR-0002).

```mermaid
flowchart LR
  customer --> signon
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
| `catalog` | Browse, search, paging, seed catalog (FR-01–13, 70) | `CatalogService`, `CategoryView`, `ProductView`, `ItemView`, `Page<T>` | One query API for screens, cart and REST (ADR-0019). |
| `signon` | Sign-on and sign-off, cookie, protection, CSRF, sign-up step 1 (FR-21–38) | `UserRegistration`, `PendingRegistration`, `SignedOn` (event), `SignOnUrls` | Owns the single `SecurityFilterChain` (ADR-0009–0011). |
| `customer` | Account, sign-up step 2, profile locale (FR-18, 39–48, 13 profile part) | `CustomerService`, `CustomerView`, `ProfileView`, `AccountForm`, `ContactInfo`, `Address` | Listens to `SignedOn` to set the locale. |
| `cart` | Session cart (FR-15, 49–57, 74) | `Cart` (session bean), `CartService`, `CartView`, `CartLine` | Prices are read from `catalog` at view time. |
| `order` | Checkout, order ID, hand-off (FR-25, 57–68) | `CheckoutService`, `OrderPlaced`, `PurchaseOrderOutbox`, `PlacedOrderDocument` | Contains the OPC adapter (ADR-0007). |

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
| `create_customer.screen` | GET | customer | `create_customer` (needs a pending registration) | |
| `createcustomer.do` | POST | customer | 302 → saved request or `main.screen` | |
| `customer.do` | GET | customer | `customer` (no action = view) | Auth |
| `customer.do` `action=update` | POST | customer | 302 → `customer.screen`, or re-rendered edit form | Auth |
| `customer.screen` | GET | customer | `customer` | Auth |
| `update_customer.screen` | GET | customer | `edit_customer` | Auth |
| `cart.do` | GET (no action) | cart | `cart` | |
| `cart.do` `action=purchase&itemId` | POST | cart | 302 → `cart.screen`; unknown item → 404 | |
| `cart.do` `action=remove&itemId` | POST | cart | 302 → `cart.screen` | |
| `cart.do` `action=update&itemQuantity_<id>` | POST | cart | 302 → `cart.screen`, or `cart` with a field message | |
| `cart.screen` | GET | cart | `cart` | |
| `enter_order_information.screen` | GET | order | `enter_order_information` | Auth |
| `order.do` | POST | order | `order_complete`, `cart_empty_order_error`, or re-rendered form | Auth |
| `cart_empty_order_error.screen`, `general_error.screen` | GET | shared/order | the screen | |
| any other path | any | shared | localized 404 (FR-26, FR-73) | |

- GET on a POST-only action returns 405 (FR-34). `cart.do` with an action and GET returns 405.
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
  F-->>U: 302 signon.screen (request saved)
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
  C->>G: items(ids, locale)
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
  E->>A: after commit: OrderPlaced
  A->>A: build PO 1.1 DOM, serialize UTF-8 with DOCTYPE
  A->>X: record(orderId, xml)
  A-->>E: completed
```
Any exception before commit rolls back. No event is stored, the cart is kept, and the global handler renders
`general_error` (FR-66). The sequence value is not reused, so an ID gap is possible (NFR-17).

**Account edit** (FR-42–48): `GET update_customer.screen` → the form bound from `CustomerView`, with the card number
empty and the masked hint → `POST customer.do action=update` → Bean Validation → on errors re-render with values,
otherwise `CustomerService.update` (an empty card number keeps the stored one) → `CurrentLocale.set(preferred)` →
302 `customer.screen`.

**Locale change** (FR-14–17): `GET changelocale.do?locale=ja_JP` → an unknown value becomes `en_US` →
`CurrentLocale.set` → redirect to `referring_screen` (parameter, else the `Referer` path) only if it is in
`ScreenPaths` with the same context, else `main.screen`. The cart is re-priced on next view because prices are never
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
             properties: { status: { type: integer }, error: { type: string }, correlationId: { type: string } } }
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
    put: { summary: "Account form; empty cardNumber keeps stored", responses: { "200": {}, "400": {}, "401": {} } }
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
| `order.OrderPlaced` | `CheckoutService` → `order.internal.OpcHandoffListener` (`@ApplicationModuleListener`) | Inside the checkout transaction | Stored in the JPA event publication registry; delivered after commit; marked complete when the listener returns; incomplete ones are resubmitted on restart. Externalizable later (OOS-6). |
| `signon.SignedOn` | Sign-on success handler, sign-up → `customer.internal.ProfileLocaleListener` (`@EventListener`, synchronous) | After authentication, same request | In-process only; not stored. |

`OrderPlaced` (record; `toString` never prints the card number or addresses in full, NFR-13):
`orderId` (String `"1001"+n`), `userId`, `email`, `orderDate` (`LocalDate`), `locale` (`Locale`), `billTo` and
`shipTo` (`ContactInfo`: familyName, givenName, street1, street2, city, state, zip, country, email, phone),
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

`PurchaseOrderOutbox` (port): `record(String orderId, String xml)`, `List<PlacedOrderDocument> all()`, `clear()`.
`InMemoryPurchaseOrderOutbox` is the only implementation. It is a stub for OPC and is cleared by the test reset.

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
- **Locations:** `db/migration` (schema, every profile) and `db/seed` (dev/test only). The catalog seed is SQL
  generated once from `Populate-UTF8.xml` (5 categories, 16 products, 28 items, 83 detail rows). Demo users and
  customers come from one Java migration (`V1000__DemoAccounts`) that BCrypt-hashes passwords and encrypts card
  numbers through the `customer` converter, reading the demo values from the seed resource, labeled demo.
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

## 8. Validation (ADR-0016 + addendum, ADR-0012 + addendum, ADR-0020)

| Form | Field rules |
|---|---|
| Sign-up step 1 (`createuser.do`) | `j_username` not blank, ≤25 chars, no `%` or `*`; `j_password` not blank, ≤25 chars; `j_password_2` equals `j_password`. A duplicate gives `duplicate_account.screen`. |
| Contact (account create/edit; order `_a` and `_b`) | Required: family name, given name, street 1, city, state, postal code, phone. Optional: street 2, country, email (email format checked when present). |
| Card (account create/edit) | Number: digits, spaces or dashes, 12–19 digits; on edit an empty field means keep. Type ∈ {Java(TM) Card, Duke Express, Meow Card} ∪ {stored}. Month ∈ 01–12 ∪ {stored}. Year ∈ 2001–2005 ∪ {stored}. |
| Profile | Language ∈ {en_US, ja_JP, zh_CN}; favourite category ∈ {BIRDS, CATS, DOGS, FISH, REPTILES}; my-list and banner booleans. |
| Cart update | Integer; ≤0 or non-numeric removes; >999 gives field message `cart.quantity.max`, line unchanged. |

- Option lists: state {California, New York, Texas}. Country: account form {USA (United States), Canada, Japan,
  China}; order billing the same; order shipping without China.
- Message keys are `<form>.<field>.<rule>` (for example `contact.familyName.required`), English in the base bundle.
- The card-number pattern is a design value introduced by ADR-0016; legacy had none.

## 9. Security (ADR-0009–0014, 0026)
- One `SecurityFilterChain` in `signon.internal`:
  - form login: `loginPage("/signon.screen")`, `loginProcessingUrl("/j_signon_check")`, parameters `j_username` and
    `j_password`, failure URL `/signon_error.screen`;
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
| `NotFoundException` (unknown ID or not in locale), no handler found | 404 localized `not_found` | 404 `Error` |
| `HttpRequestMethodNotSupportedException` | 405 | 405 `Error` |
| `CartEmptyException` | `cart_empty_order_error` (200) | 409 `Error` |
| `DuplicateUsernameException` | `duplicate_account` (200) | 409 `Error` |
| `MethodArgumentNotValidException` / `BindException` | form re-render | 400 `Error` + `fields` |
| any other `Exception` (including `OrderIdAllocationException`, `CatalogLookupException`) | 500 `general_error` with correlation ID | 500 `Error` |

`spring.mvc.throw-exception-if-no-handler-found` and static-resource mapping are set so that unknown paths reach the
handler. The 404 page never includes the requested path.

## 11. Configuration (`application.yml`)

| Key | Default | dev | test | prod |
|---|---|---|---|---|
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

## 12. Allowed dependencies (ADR-0001: nothing else without a stop)
- Spring Boot parent (newest GA at scaffold; versions recorded in the ADR-0001 addendum).
- Starters: `web`, `thymeleaf`, `security`, `data-jpa`, `validation`.
- `com.h2database:h2` (runtime).
- `org.flywaydb:flyway-core`, plus `flyway-database-h2` only if the pinned Flyway needs it (checked at scaffold).
- `spring-modulith-starter-core`, `spring-modulith-starter-jpa`; test: `spring-modulith-starter-test`.
- Test: `spring-boot-starter-test` (JUnit 5, AssertJ, Mockito, JsonPath), `spring-security-test`.
- Profile `e2e`: `com.microsoft.playwright:playwright`.
- Plugins: `maven-compiler-plugin` (`-Xlint:all -Werror`), `spotless-maven-plugin` (google-java-format),
  `jacoco-maven-plugin` (80/70 gate), `maven-surefire-plugin` and `maven-failsafe-plugin`.
- JDK only: `javax.crypto` (AES-GCM), JAXP (XML), `java.text.NumberFormat`.

## 13. Test design (ADR-0022 + addendum)
- **Layout:** `app/src/test/java/com/example/petstore/contract/<slice>/…ContractTest.java`, fixtures in
  `app/src/test/resources/contract/` (DTDs, expected XML values, legacy text tables per locale).
  `contract/support/` holds `ContractTestBase` (`@SpringBootTest`, MockMvc, `test` profile, Flyway reset extension)
  and `FixedTestBeans` (Clock `2026-01-15T10:00Z`, zone UTC, fixed nonce, correlation ID `test-correlation-id`).
- **Tags:** each class has exactly one slice tag (`shared`, `catalog`, `signon`, `customer`, `cart`, `order`). Each
  test has exactly one of `parity`/`deviation`. Deviation display names are `[FR-nn][ADR-nnnn] …`, parity names
  `[FR-nn] …`; REST tests add `[ADR-0004]` and are tagged `deviation`.
- **Pending gate:** the pom property `contract.pending` (Surefire/Failsafe `excludedGroups`) starts as
  `shared,catalog,signon,customer,cart,order`. Each slice task removes its tag.
- **Tag meta-test:** a unit test in `com.example.petstore.testsupport` scans the `contract` classes and enforces the
  tag rules. The JUnit XML carries no tags, so `equivalence_matrix.py` reads parity vs deviation from the `[ADR-…]`
  prefix, and the meta-test keeps the two consistent.
- **Contract surface created by the scaffold** (so the suite compiles before the slices exist): `order.OrderPlaced`
  and its nested records, `order.PurchaseOrderOutbox`, `order.PlacedOrderDocument`, `shared.Money`, and the
  `FixedTestBeans` interfaces (`shared.NonceSource`, `shared.CorrelationIdSupplier`). Signatures only.
- **Event tests:** Modulith `Scenario` (`@ApplicationModuleTest` in `order`) and contract tests read the outbox.
- **E2E:** Playwright journeys in the `contract/e2e` package, tagged as above, run only with `-Pe2e`.

## 14. MongoDB mapping (spike only, ADR-0024)
On the spike branch, `catalog` repositories get a MongoDB implementation behind the same `catalog.internal`
repository interfaces; nothing changes in the main build.

| Collection | Document | Indexes |
|---|---|---|
| `categories` | `{_id: "FISH", details: {en_US: {name, image, descn}, ja_JP: {…}, zh_CN: {…}}}` | `_id` |
| `products` | `{_id: "FI-SW-01", categoryId, details: {<locale>: {name, image, descn}}}` | `categoryId`; `details.<locale>.name` per locale |
| `items` | `{_id: "EST-1", productId, categoryId, details: {<locale>: {listPrice: Decimal128, unitCost: Decimal128, image, descn, attrs: [..5]}}}` | `productId`; `categoryId` |

- "No row in locale" = the `details.<locale>` key is absent (FR-11).
- Ordering by name uses `details.<locale>.name`.
- Paging uses `skip`/`limit` with `count+1`.
- Search is case-insensitive `$regex` on lower-cased fields with the keyword regex-quoted, except that `%` maps to
  `.*` and `_` to `.` (FR-06, FR-07).
- `Decimal128` ↔ `BigDecimal` converters keep the scale.
- Testcontainers MongoDB on the spike branch only.
- Deferred: an `orderHistory` collection fed by an `OrderPlaced` listener (decided at the spike start). Customer,
  signon, `order_id_seq` and the event registry stay relational.

## 15. Design choices

| DC | Choice | ADR |
|---|---|---|
| DC-1 | Java 21, newest Boot GA pinned at scaffold, rewrite not port | [0001](adr/0001-platform-and-dependency-baseline.md) |
| DC-2 | Five slices + `shared`; controllers inside modules | [0002](adr/0002-module-boundaries.md) |
| DC-3 | Thymeleaf on legacy URLs; one template set + bundles | [0003](adr/0003-ui-thymeleaf-legacy-urls-bundles.md) |
| DC-4 | `/api/v1` JSON mirroring the slices, same session and CSRF | [0004](adr/0004-rest-api.md) |
| DC-5 | H2 + Spring Data JPA + Flyway; seed in a dev/test location | [0005](adr/0005-persistence-h2-jpa-flyway.md) |
| DC-6 | `order_id_seq`, ID `"1001"+n`, empty-cart check first | [0006](adr/0006-order-id-sequence.md) |
| DC-7 | `OrderPlaced` + JPA publication registry; PO 1.1 XML at the edge; in-memory outbox stub | [0007](adr/0007-order-handoff-modulith-event.md) |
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
| DC-23 | Contract tags parity/deviation + slice; pending list; FR vs NFR rows; Playwright `e2e` | [0022](adr/0022-test-strategy.md) |
| DC-24 | Minimal GitHub Actions + Gitleaks | [0023](adr/0023-ci-scope.md) |
| DC-25 | MongoDB only as a catalog spike on a branch | [0024](adr/0024-mongodb-branch-spike.md) |
| DC-26 | New same-subject GIFs at legacy paths; SVG home map | [0025](adr/0025-placeholder-images.md) |
| DC-27 | Demo pre-fill behind `petstore.demo-prefill` | [0026](adr/0026-demo-credential-prefill.md) |
| DC-28 | Context path `/petstore`; `/` → `main.screen` | [0027](adr/0027-context-root-and-landing.md) |
