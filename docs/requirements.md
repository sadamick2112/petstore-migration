# Requirements — Pet Store 1.3.1_02 petstore → Java 21 / Spring Boot

Functional (FR) and non-functional (NFR) requirements. Each one is traced to legacy evidence and to the audit
(`docs/discovery/audit.md`) and ADRs (`docs/adr/`).

**Evidence paths.**
- `LS/` is `legacy/petstore1.3.1_02/src/`.
- `P/` is `LS/apps/petstore/src/`.
- A bare Java file name (for example `SignOnFilter.java:135-148`) is the file cited for it in the discovery component
  docs (`docs/discovery/*.md`), as in `audit.md`.

**Verification levels** (FR rows only; parsed by `scripts/equivalence_matrix.py`):
- `Contract`: a locked contract test asserts behavior that matches legacy (`@Tag("parity")`). Display name
  `[FR-nn] …`.
- `Contract (deviation: ADR-nnnn)`: a locked contract test asserts an approved, intentional difference
  (`@Tag("deviation")`). Display name `[FR-nn][ADR-nnnn] …`.
- `Design review` / `Not verified`: no automated test (none used so far).

**Rules for this file** (ADR-0022 and its addendum):
- A "Fix in migration" audit finding whose result a test can observe through HTTP, JSON or the order hand-off is an
  **FR** at the deviation level.
- A fix with nothing observable is an **NFR** that names its proof. NFRs are not in the equivalence matrix.
- A behavior with a parity part and a fixed part is split into two FRs. Each deviation row names exactly one ADR.
- REST tests (ADR-0004) reuse the FR of the behavior they expose and add `[ADR-0004]`. FR-75 covers the API surface
  itself.
- Table cells never contain a pipe character; the matrix parser splits on it.

## 1. Catalog and search

| ID | Behavior | Legacy evidence | Verification |
|---|---|---|---|
| FR-01 | `main.screen` shows the home page with one link per category (FISH, DOGS, REPTILES, CATS, BIRDS) to `category.screen?category_id=<id>`. | `P/docroot/main.jsp`; `P/docroot/WEB-INF/screendefinitions_en_US.xml:45-53` | Contract |
| FR-02 | Every screen that has the sidebar lists the 5 categories of the current locale, ordered by name, linking to `category.screen`. | `P/docroot/sidebar.jsp`; `P/docroot/CatalogDAOSQL.xml:71-77` | Contract |
| FR-03 | `category.screen?category_id=X` lists the category's products ordered by name, paged by `start` and `count` (defaults 0 and 2), with previous/next links when there are more. Each product links to `product.screen?product_id=`. | `P/docroot/category.jsp:66-72`; `P/docroot/CatalogDAOSQL.xml:85-91`; `Page.java:45-94` | Contract |
| FR-04 | `product.screen?product_id=Y` lists the product's items with attribute, product name and list price, a link to `item.screen` and an Add to Cart action, paged by `start` and `count` (defaults 0 and 2) with previous/next links. | `P/docroot/product.jsp:66-72,80-115,130-146`; `P/docroot/CatalogDAOSQL.xml:102-111` | Contract |
| FR-05 | `item.screen?item_id=Z` shows the image, description, attributes, List Price (list price) and Your Price (unit cost), and an Add to Cart action. | `P/docroot/item.jsp:62-77`; `P/docroot/CatalogDAOSQL.xml:92-101` | Contract |
| FR-06 | `search.screen?keywords=` splits the query on whitespace and returns the items of the current locale that match ANY keyword in name, category ID or description. User-typed `%` and `_` act as wildcards. Results show unit cost and are paged; an empty query or no match shows the no-results message (AUD-20, AUD-46). | `GenericCatalogDAO.java:343-366,410-438`; `P/docroot/CatalogDAOSQL.xml:112-127`; `P/docroot/search.jsp:63-124` | Contract |
| FR-07 | Search is case-insensitive: an upper- or mixed-case keyword matches (keywords lower-cased with `Locale.ROOT`) (AUD-44). | `GenericCatalogDAO.java:343-366`; `P/docroot/CatalogDAOSQL.xml:112-127` | Contract (deviation: ADR-0019) |
| FR-08 | Only the first 10 keywords of a search are used (AUD-44). | `GenericCatalogDAO.java:343-366` | Contract (deviation: ADR-0019) |
| FR-09 | Paging `count` is capped at 50. A non-numeric or negative `start` or `count` falls back to the default (AUD-61). | `P/docroot/category.jsp:66-72`; `CatalogHelper.java:97-147`; `GenericCatalogDAO.java:194-204` | Contract (deviation: ADR-0019) |
| FR-10 | Catalog names, descriptions and prices come from the current locale's rows, each price in that locale's currency: EST-1 list price 16.50 USD (en_US), 1951 JPY (ja_JP), 142 CNY (zh_CN). Asserted by amount and currency code (AUD-64). | `P/docroot/populate/Populate-UTF8.xml:552-571`; `P/docroot/ja/cart.jsp:49`; `P/docroot/zh/cart.jsp:49` | Contract |
| FR-11 | A category, product or item with no row in the current locale (an unknown ID, or EST-15 in ja_JP) is absent from lists and search, and its screen returns the localized 404 page (AUD-65). | `P/docroot/populate/Populate-UTF8.xml:882-897`; `GenericCatalogDAO.java:174,227,294` | Contract (deviation: ADR-0018) |
| FR-12 | Rendered catalog pages reference images by their legacy paths (`images/<name>.gif`), as named in the seed data. | `P/docroot/images/`; `P/docroot/populate/Populate-UTF8.xml:204-1198` | Contract |
| FR-13 | For a signed-on user, the my-list area lists up to 10 products of the profile's favourite category and the advice banner shows that category's banner, each controlled by the profile's my-list and banner preferences. | `P/docroot/mylist.jsp`; `P/docroot/advice_banner.jsp`; `BannerHelper.java` | Contract |

## 2. Locale and screen text

| ID | Behavior | Legacy evidence | Verification |
|---|---|---|---|
| FR-14 | The session locale defaults to en_US. Supported locales are en_US, ja_JP and zh_CN. An unknown locale falls back to en_US (AUD-63 rules 1 and 4). | `P/docroot/WEB-INF/web.xml:91-117`; `MainServlet.java:110-113`; `TemplateServlet.java:157-166` | Contract |
| FR-15 | `changelocale.do?locale=<code>` sets the session locale, and the cart is re-priced in that locale (AUD-63 rule 2). | `ChangeLocaleHTMLAction.java:68-84`; `ChangeLocaleEJBAction.java:62-66` | Contract |
| FR-16 | After `changelocale.do` the user returns to the referring screen if it is a known screen of this app, otherwise to `main.screen`. No client-supplied state is deserialized (AUD-12). | `ClientStateFlowHandler.java:70-101`; `P/docroot/WEB-INF/mappings.xml:99-102` | Contract (deviation: ADR-0018) |
| FR-17 | A `locale` request parameter on a screen request overrides the locale for that request only (AUD-63 rule 3). | `TemplateServlet.java:157-166` | Contract |
| FR-18 | Sign-on and account create/update set the session locale from the profile's preferred language. Sign-off keeps the current locale (AUD-63 rules 5 and 6). | `SignOnNotifier.java:139-141`; `CustomerEJBAction.java:101-145`; `SignOffHTMLAction.java:69-81` | Contract |
| FR-19 | Each screen shows the legacy visible text of the current locale (titles, labels, messages), including the partly English ja_JP titles (AUD-62). | `P/docroot/WEB-INF/screendefinitions_en_US.xml`; `screendefinitions_ja_JP.xml`; `screendefinitions_zh_CN.xml`; `P/docroot/ja/`; `P/docroot/zh/` | Contract |
| FR-20 | Every HTML response, error pages included, is UTF-8 (AUD-66). | `EncodingFilter.java:59-78`; `TemplateServlet.java:249` | Contract (deviation: ADR-0018) |

## 3. Sign-on, sign-off and sign-up

| ID | Behavior | Legacy evidence | Verification |
|---|---|---|---|
| FR-21 | The `signon.screen` form posts `j_username` and `j_password` to `j_signon_check`. Valid credentials sign the user on and redirect to the protected page that was originally requested. | `SignOnFilter.java:106-152,154-207`; `P/docroot/signon.jsp:53-128` | Contract |
| FR-22 | The four demo users (`j2ee`, `j2ee-ja`, `shopper`, `j2ee-zh`) sign on with their demo passwords. | `P/docroot/populate/Populate-UTF8.xml:72-84` | Contract |
| FR-23 | An unknown user and a wrong password both redirect to `signon_error.screen`, with identical content (AUD-15). | `SignOnEJB.java:71-78`; `SignOnFilter.java:203-205` | Contract |
| FR-24 | An anonymous request to `customer.screen`, `customer.do`, `enter_order_information.screen` or `signon_welcome.screen` shows the sign-on form at the same URL (server-side forward, no redirect); after sign-on the user is returned to that page (AUD-3). | `P/docroot/WEB-INF/signon-config.xml:50-79`; `SignOnFilter.java:135-148` | Contract |
| FR-25 | `order.do` and `update_customer.screen` also require sign-on (AUD-5, AUD-6). | `P/docroot/WEB-INF/signon-config.xml:50-79`; `P/docroot/WEB-INF/mappings.xml:78-80`; `screendefinitions_en_US.xml:92-99` | Contract (deviation: ADR-0010) |
| FR-26 | A screen or action reached through an extra path segment (for example `/x/customer.screen`, `/x/customer.do`) returns the localized 404 page (AUD-4). | `SignOnFilter.java:109-114`; `RequestProcessor.java:119-126`; `TemplateServlet.java:169-173` | Contract (deviation: ADR-0010) |
| FR-27 | The session ID changes when the user signs on (AUD-1). | `SignOnFilter.java:186-202` | Contract (deviation: ADR-0009) |
| FR-28 | A sign-on with no saved original request redirects to `main.screen` (OQ23). | `SignOnFilter.java:200-201` | Contract (deviation: ADR-0009) |
| FR-29 | With "remember me" checked, sign-on sets cookie `bp_signon` holding the username with a 31-day max age. The sign-on form pre-fills the username from it, and signing on without the box deletes it. The cookie never authenticates (AUD-16). | `SignOnFilter.java:79,164-183`; `P/docroot/signon.jsp:65-73` | Contract |
| FR-30 | The `bp_signon` cookie is HttpOnly and SameSite=Lax, and its value is URL-encoded (AUD-16). | `SignOnFilter.java:164-183` | Contract (deviation: ADR-0014) |
| FR-31 | With demo pre-fill on (test profile), the sign-on form is pre-filled with the demo account when there is no `bp_signon` cookie, and the create-customer form with the demo values. | `P/docroot/signon.jsp:91-109`; `P/docroot/create_customer.jsp` | Contract |
| FR-32 | The banner shows "Sign in" (to `signon_welcome.screen`) when anonymous and "Sign out" when signed on, plus the Account (`customer.do`) and Cart (`cart.do`) links, the search form and the three locale links. | `P/docroot/banner.jsp:61-67`; `P/docroot/WEB-INF/screendefinitions_en_US.xml` | Contract |
| FR-33 | `signoff.do` shows `signoff.screen` ("You are signed out."), ends the session, keeps the locale and starts a fresh, empty cart. | `SignOffHTMLAction.java:69-82`; `P/docroot/signoff.jsp:45-50` | Contract |
| FR-34 | `cart.do` with an action (`purchase`, `remove`, `update`) and `signoff.do` accept POST only on the same paths and parameters; GET returns 405. `cart.do` without an action stays a GET view of the cart. Every POST, HTML or REST, needs a CSRF token; without it the request gets 403 (AUD-22). | `MainServlet.java:97-106`; `P/docroot/item.jsp:72-77`; `P/docroot/cart.jsp:71-77`; `P/docroot/banner.jsp:61-67` | Contract (deviation: ADR-0011) |
| FR-35 | The new-customer form on `signon.screen` posts `j_username`, `j_password` and `j_password_2` to `createuser.do`, which leads to `create_customer.screen`. | `P/docroot/signon.jsp:131-183`; `P/docroot/WEB-INF/mappings.xml:86-88` | Contract |
| FR-36 | Registration accepts a username of up to 25 characters without `%` or `*`, and a password of up to 25 characters with no minimum length (AUD-14). | `UserEJB.java:61-81`; `UserLocal.java:46-47` | Contract |
| FR-37 | A registration that breaks a rule (empty username or password, over 25 characters, `%` or `*` in the username, confirmation not equal to the password) re-renders the form with a field error and creates nothing (AUD-14). | `CreateUserHTMLAction.java:76-88`; `CreateUserEJBAction.java:78-103` | Contract (deviation: ADR-0012) |
| FR-38 | Registering a username that already exists shows `duplicate_account.screen` (AUD-38, AUD-52). | `CreateUserEJBAction.java:84-101`; `P/docroot/WEB-INF/mappings.xml:109` | Contract |
| FR-39 | `createcustomer.do` creates the user and the customer in one transaction, signs on that user, and returns to the original page or `main.screen`. Abandoning sign-up after `createuser.do` leaves no user (AUD-39). | `P/docroot/WEB-INF/mappings.xml:86-93`; `CustomerEJBAction.java:84-110`; `CreateUserFlowHandler.java:64-69` | Contract (deviation: ADR-0009) |
| FR-40 | After sign-up the session is signed on as the new user only. The traced AUD-2 sequence (register, `createuser.do` with another user's name, `createcustomer.do`) cannot sign on as that other user (AUD-2). | `CreateUserHTMLAction.java:76-87`; `CustomerHTMLAction.java:256-264`; `SignOnNotifier.java:113-129` | Contract (deviation: ADR-0009) |
| FR-41 | An infrastructure failure during sign-up shows `general_error.screen`, not `duplicate_account.screen` (AUD-38). | `CreateUserEJBAction.java:84-101` | Contract (deviation: ADR-0009) |

## 4. Account

| ID | Behavior | Legacy evidence | Verification |
|---|---|---|---|
| FR-42 | `customer.do` with no action shows `customer.screen`, a read-only view of contact info, address, card type and expiry, and profile (language, favourite category, my-list and banner preferences), with a link to `update_customer.screen`. | `P/docroot/customer.jsp`; `P/docroot/WEB-INF/mappings.xml:95-97` | Contract |
| FR-43 | The `update_customer.screen` form posts `action=update` to `customer.do`. The saved values then appear on `customer.screen`, and the locale follows the new preferred language. | `P/docroot/edit_customer.jsp:49-50`; `CustomerEJBAction.java:84-145` | Contract |
| FR-44 | The card number is shown masked (`****` + last 4 digits) on `customer.screen` and as the hint on the edit form, never in full (AUD-18). | `P/docroot/customer.jsp:131-133`; `P/docroot/edit_customer.jsp:212-218` | Contract (deviation: ADR-0013) |
| FR-45 | On edit, an empty card-number field keeps the stored number; a non-empty one replaces it (AUD-18). | `P/docroot/edit_customer.jsp:212-218` | Contract (deviation: ADR-0013) |
| FR-46 | On account create and edit, a missing required contact field (last name, first name, street, city, state, postal code, phone) re-renders the same form with localized field errors and the entered values kept (AUD-40). | `CustomerHTMLAction.java:182-252` | Contract (deviation: ADR-0016) |
| FR-47 | Card number (digits with spaces or dashes), card type, expiry month and expiry year are each validated (AUD-41). | `CustomerHTMLAction.java:140-178` | Contract (deviation: ADR-0016) |
| FR-48 | Create and edit offer the same option lists (Java(TM) Card, Duke Express, Meow Card; months 01–12; years 2001–2005). A stored value not in a list is shown selected and kept on resubmit (OQ24). | `P/docroot/create_customer.jsp:144-172`; `P/docroot/edit_customer.jsp:230-263` | Contract (deviation: ADR-0016) |

## 5. Cart

| ID | Behavior | Legacy evidence | Verification |
|---|---|---|---|
| FR-49 | `cart.do` `action=purchase&itemId=X` adds the item with quantity 1; adding it again resets its quantity to 1 (AUD-42). | `ShoppingCartLocalEJB.java:111-113`; `CartHTMLAction.java:91-94` | Contract |
| FR-50 | `action=remove&itemId=X` removes the line. `action=update` with `itemQuantity_<id>=n` sets each quantity; 0, a negative number or a non-numeric value removes the line (AUD-42). | `ShoppingCartLocalEJB.java:119-127`; `CartHTMLAction.java:99-121` | Contract |
| FR-51 | `cart.screen` shows each line (item link, quantity, list price) and the total (sum of list price × quantity in the locale's currency), with a Check Out link. An empty cart shows "Your Shopping Cart is Empty.". The item count is the number of distinct items (AUD-42, AUD-46). | `P/docroot/cart.jsp:42-108`; `ShoppingCartLocalEJB.java:96-102,129-144` | Contract |
| FR-52 | The cart needs no sign-on and is kept when the user signs on. | `P/docroot/WEB-INF/signon-config.xml:50-79`; `SignOnEJBAction.java:77-97` | Contract |
| FR-53 | Cart lines keep the order in which items were first added. Order line items and their `LineNum` follow the same order (AUD-48). | `ShoppingCartLocalEJB.java:88`; `OrderEJBAction.java:133-145` | Contract (deviation: ADR-0020) |
| FR-54 | A quantity above 999 is rejected with a field message and the line is unchanged (AUD-42). | `P/docroot/cart.jsp:80`; `CartHTMLAction.java:110-117` | Contract (deviation: ADR-0020) |
| FR-55 | Adding an unknown item, or one with no row in the current locale, leaves the cart unchanged and returns the localized 404 page (AUD-43). | `CartHTMLAction.java:91-94`; `ShoppingCartLocalEJB.java:83-109` | Contract (deviation: ADR-0020) |
| FR-56 | After a switch to a locale with no row for a cart item (EST-15 in ja_JP), the line stays, shows the en_US text with no price, is marked not purchasable, and is excluded from the total and the order. If no purchasable line remains, checkout behaves as an empty cart. | `P/docroot/populate/Populate-UTF8.xml:882-897`; `ShoppingCartLocalEJB.java:76-78,83-109` | Contract (deviation: ADR-0020) |
| FR-57 | The cart total, the order total and the XML `TotalPrice` come from one BigDecimal calculation at the currency scale and are always equal (AUD-45). | `ShoppingCartLocalEJB.java:133-144`; `OrderEJBAction.java:123,137-146` | Contract (deviation: ADR-0017) |

## 6. Checkout and order hand-off

| ID | Behavior | Legacy evidence | Verification |
|---|---|---|---|
| FR-58 | Check Out leads to `enter_order_information.screen`: billing (`_a`) and shipping (`_b`) fields pre-filled from the account, state select (California, New York, Texas), country select (shipping omits China), and no card fields. | `P/docroot/enter_order_information.jsp:48-326`; `P/docroot/WEB-INF/signon-config.xml:66-71` | Contract |
| FR-59 | A valid `order.do` shows `order_complete.screen` with "Your Order is Complete", the order ID and the billing email, and empties the cart. No stock check is made (AUD-36). | `OrderEJBAction.java:90-168`; `P/docroot/order_completed.jsp:45-55`; `P/docroot/populate/PopulateSQL.xml:146-161` | Contract |
| FR-60 | Order IDs are `"1001"` + a counter, unpadded: the first order after a fresh start is `10011`, the next `10012` (AUD-34). | `CounterEJB.java:58-71`; `OrderEJBAction.java:110` | Contract |
| FR-61 | Checking out an empty cart shows `cart_empty_order_error.screen` and consumes no order ID: the next real order still gets the next number (AUD-33, AUD-52). | `OrderEJBAction.java:110,130-132`; `P/docroot/WEB-INF/mappings.xml:108` | Contract (deviation: ADR-0006) |
| FR-62 | A missing required billing or shipping field (last name, first name, street, city, state, postal code, phone; email and country optional) re-renders the order form with field errors and places no order (AUD-40). | `OrderHTMLAction.java:88-158` | Contract (deviation: ADR-0016) |
| FR-63 | A successful checkout hands off exactly one PurchaseOrder 1.1 document that is valid against the legacy DTD and has the legacy DOCTYPE public ID and `locale` attribute. OrderId, UserId (the signed-on user), EmailId (billing email), ShippingInfo (`_b`), BillingInfo (`_a`), and one LineItem per purchasable line (CategoryId, ProductId, ItemId, LineNum, Quantity, UnitPrice = list price) all have the expected values (AUD-68). | `PurchaseOrder.java:60-61,256-276`; `LS/components/purchaseorder/src/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd:38-68`; `OrderEJBAction.java:110-146` | Contract |
| FR-64 | The order is handed off only if checkout commits: a checkout that rolls back hands off nothing (AUD-30). | `AsyncSenderEJB.java:68-90`; `LS/components/asyncsender/src/ejb-jar.xml:122-132` | Contract |
| FR-65 | `TotalPrice` and `UnitPrice` are written as plain decimals at the currency scale (`16.50`, `1951`), not `Float.toString` (OQ22). | `XMLDocumentUtils.java:305-311`; `OrderEJBAction.java:123,137-146` | Contract (deviation: ADR-0007) |
| FR-66 | If a step inside the checkout transaction fails (order ID allocation, cart read, event publication), the user sees `general_error.screen`, nothing is handed off and the cart is kept. A failure of the hand-off listener after commit does not reach the user (see NFR-18) (AUD-29, AUD-31, AUD-35). | `OrderEJBAction.java:99-110,147-168`; `ShoppingCartLocalEJB.java:146-148` | Contract (deviation: ADR-0007) |
| FR-67 | `OrderDate` is today's date from the injected clock in zone `petstore.time-zone` (default UTC), formatted `yyyy-MM-dd` (AUD-47). | `OrderEJBAction.java:118`; `PurchaseOrder.java:73` | Contract (deviation: ADR-0007) |
| FR-68 | Every order carries the dummy card with `CardType` Duke Express and `ExpiryDate` 10/2001, and `CardNumber` masked as `****2334` in the event and the XML. The customer's own card is never used (AUD-19). | `OrderHTMLAction.java:82`; `CreditCard.java:68-73,108-112` | Contract (deviation: ADR-0008) |

## 7. Platform behavior visible to users

| ID | Behavior | Legacy evidence | Verification |
|---|---|---|---|
| FR-69 | User-entered and database values are HTML-escaped on every screen (for example, a search for `<b>x</b>` is shown as text) (AUD-21). | `LS/lib/jstl/c.tld:82-104`; `P/docroot/search.jsp:89` | Contract |
| FR-70 | There is no `/Populate` endpoint (404). In dev and test the app starts with the seed data, with no setup request (AUD-7, AUD-8, AUD-9, AUD-60). | `P/docroot/WEB-INF/web.xml:120-138,155-158`; `PopulateServlet.java:104-177`; `P/docroot/index.jsp:77-80`; `P/docroot/populating.jsp:47` | Contract (deviation: ADR-0005) |
| FR-71 | `/petstore/` and `/petstore/index.jsp` redirect to `main.screen`. | `P/docroot/WEB-INF/web.xml:165-167`; `P/docroot/index.jsp:77-85` | Contract (deviation: ADR-0027) |
| FR-72 | An unexpected error shows the localized `general_error.screen` with a generic message and a correlation ID (HTTP 500), never the exception message or stack trace (AUD-11, AUD-51). | `P/docroot/general_error.jsp:51-75`; `P/docroot/WEB-INF/mappings.xml:110`; `MainServlet.java:117-128` | Contract (deviation: ADR-0015) |
| FR-73 | An unknown `*.screen` or `*.do` returns the localized 404 page without echoing the requested name (AUD-10). | `TemplateServlet.java:248-252` | Contract (deviation: ADR-0015) |
| FR-74 | If a cart line's catalog lookup fails, the user sees the error page; the line is not silently dropped (AUD-54). | `ShoppingCartLocalEJB.java:104-106` | Contract (deviation: ADR-0015) |
| FR-75 | A JSON API under `/api/v1` exposes catalog browse and search, cart, account and checkout through the same services. It uses the same session sign-on (JSON 401 when a protected endpoint is called anonymously), the CSRF token in `X-CSRF-TOKEN`, JSON errors with a correlation ID and no trace, and money as amount plus currency code. | `P/docroot/WEB-INF/web.xml:91-158` (HTML servlets only, no API) | Contract (deviation: ADR-0004) |

## 8. Non-functional requirements

| ID | Requirement | Traces to | Proof |
|---|---|---|---|
| NFR-01 | Java 21, Spring Boot 3.5.x (last 3.x patch, pinned at scaffold) with the matching Spring Modulith 1.4.x, Maven Wrapper, executable JAR. No app server, EJB or JNDI (AUD-67, AUD-75). | ADR-0001 | Build; scaffold entry in plan-of-record |
| NFR-02 | Runs locally with `./mvnw spring-boot:run`; no Docker or external service needed to build, test or run. | ADR-0005, ADR-0024 | `verify` on a clean machine; CI |
| NFR-03 | Modules `catalog`, `customer`, `signon`, `cart`, `order`, `shared`; no access to another module's internals (AUD-73). | ADR-0002 | `ModularityTests` |
| NFR-04 | Wiring is compile-time (controllers, constructor injection); no XML routing or reflection lookups; startup fails fast on wiring errors; no exception is swallowed (AUD-53, AUD-56, AUD-77). | ADR-0003, ADR-0005, ADR-0015 | Context-load test; reviewer checklist |
| NFR-05 | Modern idioms: records, typed collections, `java.time`, no static mutable state, no ServiceLocator (AUD-72, AUD-73). | ADR-0001 | `javac -Xlint:all -Werror`; reviewer checklist |
| NFR-06 | Dead and phantom legacy wiring is not ported (AUD-69, AUD-70). | ADR-0001 | Design review |
| NFR-07 | H2 with Spring Data JPA; the schema only through Flyway versioned migrations; queries in code, nothing fetched at runtime; repositories owned by their module (AUD-55, AUD-56, AUD-67). | ADR-0005 | Module tests; Flyway validate at startup |
| NFR-08 | Seed data from `Populate-UTF8.xml` is loaded by Flyway in `dev` and `test` only and labeled demo; `prod` has no demo data (AUD-25, AUD-60). | ADR-0005 | Integration test per profile |
| NFR-09 | One transaction per user action at the service boundary; no transaction around page rendering (AUD-28, AUD-59). | ADR-0005, ADR-0019 | Unit tests; design review |
| NFR-10 | Passwords are stored as BCrypt hashes; seed users are hashed at load (AUD-13). | ADR-0012 | Integration test on `signon_user` |
| NFR-11 | The card number is AES-GCM encrypted at rest with the key from `PETSTORE_CARD_KEY`; `prod` fails to start without it; a labeled demo key is used only in `dev`/`test` (AUD-17). | ADR-0013 | Integration test on the column; unit test on the startup check |
| NFR-12 | No credentials in the repo; they come from environment variables or a git-ignored `.env` (AUD-24). | ADR-0014, ADR-0023 | Gitleaks in CI |
| NFR-13 | Passwords, card numbers and full order XML never appear in logs or `toString` (AUD-26). | ADR-0014 | Unit tests on `toString` and log capture |
| NFR-14 | The `prod` profile sets Secure on the session and `bp_signon` cookies, sends HSTS and honors forwarded headers (AUD-23). | ADR-0014 | Integration test with the prod profile |
| NFR-15 | SLF4J with levels from `application.yml`; a correlation ID per request in the MDC (AUD-50). | ADR-0015 | Unit test on the filter |
| NFR-16 | Exceptions map to screens most-specific-type first (AUD-52). | ADR-0015 | Unit test on the handler |
| NFR-17 | Order IDs come from the Flyway-managed sequence `order_id_seq` (bigint, never dropped, never reused); unique under concurrency, not gap-free (AUD-34). | ADR-0006 | Integration test with concurrent allocation |
| NFR-18 | The hand-off uses the Spring Modulith JPA event publication registry, with no XA. The OPC listener runs asynchronously after commit; if it fails, the publication stays incomplete and is resubmitted on restart. Orders are not stored as business records (AUD-30, AUD-32). | ADR-0007 | `@ApplicationModuleTest` with `Scenario` |
| NFR-19 | XML processing has external entities and network DTD loading disabled; the DTD is resolved from the classpath (AUD-74). | ADR-0007 | Unit test with an XXE payload |
| NFR-20 | No global lock: stateless services and a serializable, session-scoped cart (AUD-37). | ADR-0020 | Design review; unit test that the cart serializes |
| NFR-21 | No catalog caching; one catalog query API for screens and cart; item fields mapped correctly (AUD-49, AUD-58, AUD-59). | ADR-0019 | Unit test on the item mapping |
| NFR-22 | `application.yml` holds the 15-minute session timeout, default locale en_US, the three locales and UTF-8 (AUD-57). | ADR-0018 | Configuration test |
| NFR-23 | One Thymeleaf template set plus message bundles per locale; data is always written with `th:text`, never `th:utext` (AUD-21, AUD-62). | ADR-0003 | Unit test that scans templates |
| NFR-24 | Money is `BigDecimal` + `Currency` at the currency scale, rounded `HALF_EVEN` in one place (AUD-45). | ADR-0017 | Unit tests |
| NFR-25 | Identity comes only from the authenticated principal; no URL takes an account or order ID (AUD-27). | ADR-0010 | Design review |
| NFR-26 | Determinism: injected `Clock`; injectable nonce source and correlation-ID supplier (random only in prod); Flyway clean + migrate per test class; random test method order. | ADR-0013, ADR-0015, ADR-0022 | `scripts/repeat-verify.sh` |
| NFR-27 | Contract tests are FR-traced and tagged parity or deviation plus a slice tag; unit tests are written test-first; JaCoCo gate 80% line, 70% branch; Playwright journeys in the `e2e` profile (AUD-76). | ADR-0022 | Tag meta-test; JaCoCo; `verify -Pe2e` |
| NFR-28 | Google Java Style through Spotless, bound to `verify`; `javac -Xlint:all -Werror`. | ADR-0021 | `verify` |
| NFR-29 | GitHub Actions on push and pull request: `verify`, `verify -Pe2e`, Gitleaks, and an empty `contract.pending` list; no deployment. | ADR-0023, ADR-0022 | CI run |
| NFR-30 | Demo credential pre-fill is off by default and in `prod`. | ADR-0026 | Unit test on configuration |

## 9. Out of scope and follow-up

| ID | Item | Source |
|---|---|---|
| OOS-1 | Sign-on lockout and rate limiting (legacy has none). | AUD-15, ADR-0009 |
| OOS-2 | TLS termination at the deployment or proxy. | AUD-23, ADR-0014 |
| OOS-3 | Catalog caching, only if profiling shows a need. | AUD-58, ADR-0019 |
| OOS-4 | Classes used only by OPC, supplier or admin (PO/LineItem EJBs, TPA documents, 1.0 DTDs). | AUD-71, ADR-0001 |
| OOS-5 | The OPC, supplier and admin applications, message-driven beans, JavaMail/mailer, supplier web services. | `inventory.md` §2; technology guide §5 |
| OOS-6 | A real broker for `OrderPlaced` (Modulith externalization) and a real OPC consumer. | ADR-0007 |
| OOS-7 | Persisting orders or an order history (the legacy app does not). | AUD-32, ADR-0007, ADR-0024 |
| OOS-8 | CodeQL, Dependabot, SonarCloud. | ADR-0023 |
| OOS-9 | Optional, not scheduled: PIT mutation testing; `repeat-verify.sh` in CI. | ADR-0022, ADR-0023 |
| OOS-10 | Card-key rotation. | ADR-0013 |
| OOS-11 | A minimum password length (not legacy behavior). | ADR-0012 |
| OOS-12 | Native-speaker translation of untranslated ja/zh legacy strings and of strings new in this migration (they fall back to the base bundle). | ADR-0003 |
| OOS-13 | NFRs the legacy app does not have: metrics and tracing, scalability and high availability, accessibility audit, performance targets. | Brief; `audit.md` |
| OOS-14 | A side-by-side runtime comparison with a running legacy app (the legacy app was never run). | `plan-of-record.md` Phase 1 |
| OOS-15 | MongoDB: optional, time-boxed spike on its own branch (catalog, then account data, the order-ID counter and the event registry, with no H2 on the `mongo` profile; no order history; ADR-0024 addenda 2026-12-06 and 2026-12-07). | ADR-0024 |
| OOS-16 | Upgrade from Spring Boot 3.5.x (past open-source support) to Boot 4.x. | ADR-0001 addendum |

## 10. Audit coverage

Every audit finding and the requirement rows that cite it. Generated from the rows above; a finding with only
Preserve or Follow-up parts may map to an OOS item instead.

| Finding | Disposition | Rows |
|---|---|---|
| AUD-1 | Fix in migration | FR-27 |
| AUD-2 | Fix in migration | FR-40 |
| AUD-3 | Fix in migration, Preserve | FR-24 |
| AUD-4 | Fix in migration | FR-26 |
| AUD-5 | Fix in migration | FR-25 |
| AUD-6 | Fix in migration | FR-25 |
| AUD-7 | Fix in migration | FR-70 |
| AUD-8 | Fix in migration | FR-70 |
| AUD-9 | Fix in migration | FR-70 |
| AUD-10 | Fix in migration | FR-73 |
| AUD-11 | Fix in migration, Preserve | FR-72 |
| AUD-12 | Fix in migration, Preserve | FR-16 |
| AUD-13 | Fix in migration | NFR-10 |
| AUD-14 | Fix in migration, Preserve | FR-36, FR-37 |
| AUD-15 | Preserve, Follow-up | FR-23, OOS-1 |
| AUD-16 | Fix in migration, Preserve | FR-29, FR-30 |
| AUD-17 | Fix in migration | NFR-11 |
| AUD-18 | Fix in migration | FR-44, FR-45 |
| AUD-19 | Fix in migration | FR-68 |
| AUD-20 | Preserve | FR-06 |
| AUD-21 | Preserve | FR-69, NFR-23 |
| AUD-22 | Fix in migration | FR-34 |
| AUD-23 | Fix in migration, Follow-up | NFR-14, OOS-2 |
| AUD-24 | Fix in migration | NFR-12 |
| AUD-25 | Preserve | NFR-08 |
| AUD-26 | Fix in migration | NFR-13 |
| AUD-27 | Preserve | NFR-25 |
| AUD-28 | Preserve | NFR-09 |
| AUD-29 | Fix in migration | FR-66 |
| AUD-30 | Fix in migration, Preserve | FR-64, NFR-18 |
| AUD-31 | Fix in migration | FR-66 |
| AUD-32 | Preserve | NFR-18 |
| AUD-33 | Fix in migration, Preserve | FR-61 |
| AUD-34 | Fix in migration, Preserve | FR-60, NFR-17 |
| AUD-35 | Fix in migration | FR-66 |
| AUD-36 | Preserve | FR-59 |
| AUD-37 | Fix in migration | NFR-20 |
| AUD-38 | Fix in migration, Preserve | FR-38, FR-41 |
| AUD-39 | Fix in migration | FR-39 |
| AUD-40 | Fix in migration, Preserve | FR-46, FR-62 |
| AUD-41 | Fix in migration | FR-47 |
| AUD-42 | Fix in migration, Preserve | FR-49, FR-50, FR-51, FR-54 |
| AUD-43 | Fix in migration | FR-55 |
| AUD-44 | Fix in migration, Preserve | FR-07, FR-08 |
| AUD-45 | Fix in migration | FR-57, NFR-24 |
| AUD-46 | Preserve | FR-06, FR-51 |
| AUD-47 | Fix in migration | FR-67 |
| AUD-48 | Fix in migration | FR-53 |
| AUD-49 | Fix in migration | NFR-21 |
| AUD-50 | Fix in migration | NFR-15 |
| AUD-51 | Fix in migration | FR-72 |
| AUD-52 | Fix in migration, Preserve | FR-38, FR-61, NFR-16 |
| AUD-53 | Fix in migration | NFR-04 |
| AUD-54 | Fix in migration | FR-74 |
| AUD-55 | Fix in migration | NFR-07 |
| AUD-56 | Fix in migration | NFR-04, NFR-07 |
| AUD-57 | Preserve | NFR-22 |
| AUD-58 | Fix in migration, Follow-up | NFR-21, OOS-3 |
| AUD-59 | Fix in migration, Preserve | NFR-09, NFR-21 |
| AUD-60 | Fix in migration, Preserve | FR-70, NFR-08 |
| AUD-61 | Fix in migration, Preserve | FR-09 |
| AUD-62 | Fix in migration, Preserve | FR-19, NFR-23 |
| AUD-63 | Preserve | FR-14, FR-15, FR-17, FR-18 |
| AUD-64 | Preserve | FR-10 |
| AUD-65 | Preserve | FR-11 |
| AUD-66 | Fix in migration | FR-20 |
| AUD-67 | Fix in migration | NFR-01, NFR-07 |
| AUD-68 | Fix in migration, Preserve | FR-63 |
| AUD-69 | Fix in migration | NFR-06 |
| AUD-70 | Fix in migration | NFR-06 |
| AUD-71 | Follow-up | OOS-4 |
| AUD-72 | Fix in migration | NFR-05 |
| AUD-73 | Fix in migration | NFR-03, NFR-05 |
| AUD-74 | Fix in migration | NFR-19 |
| AUD-75 | Fix in migration | NFR-01 |
| AUD-76 | Fix in migration | NFR-27 |
| AUD-77 | Fix in migration, Preserve | NFR-04 |
