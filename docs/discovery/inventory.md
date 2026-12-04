# Discovery Inventory: Java Pet Store petstore app

> These are facts from a static reading of `legacy/`. No design is proposed here.
>
> Path shorthand:
> - `LS` = `legacy/petstore1.3.1_02/src`
> - `P` = `LS/apps/petstore/src`
>
> Per-component detail is in the sibling files: [catalog](catalog.md), [customer](customer.md), [signon](signon.md), [cart](cart.md), [purchaseorder](purchaseorder.md), [uidgen](uidgen.md), [asyncsender](asyncsender.md), [servicelocator](servicelocator.md), [xmldocuments](xmldocuments.md), [waf](waf.md), [petstore-webapp](petstore-webapp.md).
>
> Findings and proposed dispositions are in [audit.md](audit.md).

## 1. Confirmed version
**Java Pet Store Demo 1.3.1_02.** Evidence:
- `legacy/petstore1.3.1_02/docs/README:2` reads "Java Pet Store Demo 1.3.1_02".
- `legacy/petstore1.3.1_02/docs/release_notes.txt:5` names the same release.
- The source root is `legacy/petstore1.3.1_02/`.
- Descriptors use the J2EE 1.3, EJB 2.0 and Servlet 2.3 DTDs (`P/application.xml`, `P/ejb-jar.xml:41`, `P/docroot/WEB-INF/web.xml:41`).
- The documented platform is the J2EE SDK 1.3.1 RI on J2SE 1.4.1 with Cloudscape (`legacy/petstore1.3.1_02/docs/installing.html:35-39`).

**How petstore sends orders to OPC: JMS only.**
- `OrderEJBAction` calls `AsyncSender.sendAMessage(purchaseOrder.toXML())` (`P/com/sun/j2ee/blueprints/petstore/controller/ejb/actions/OrderEJBAction.java:147-153`).
- That sends a JMS `TextMessage` to `jms/opc/OrderQueue` through `jms/petstore/QueueConnectionFactory` (`P/sun-j2ee-ri.xml:488-499`).
- The `webservices/` variant uses the same queue binding (`LS/webservices/apps/petstore/src/sun-j2ee-ri.xml`). Its only change to petstore is port 8000→8080.
- That variant's JAX-RPC services cover OPC↔Supplier and admin only (`legacy/petstore1.3.1_02/docs/wschanges.html`).

## 2. Component map

### Deployed by the petstore EAR
`PetStoreEAR`, context root `/petstore` (`P/application.xml:44-72`).

| EAR module | Component | Kind | Role |
|---|---|---|---|
| `petstore.war` | petstore web app + WAF web tier + encodingfilter + signon web classes | Web | Servlets: MainServlet (`*.do`), TemplateServlet (`*.screen`), PopulateServlet (`/Populate`). Filters: SignOnFilter, EncodingFilter. Also the JSPs and listeners. |
| `petstore-ejb.jar` | petstore + WAF EJB tier | Stateful SB | ShoppingControllerEJB (WAF state machine), ShoppingClientFacadeEJB |
| `catalog-ejb.jar` | catalog | Stateless SB + DAO | Read-only localized catalog; the JSPs also call the DAO directly ("fast lane") |
| `cart-ejb.jar` | cart | Stateful SB | In-memory cart (itemId → qty); prices are looked up from the catalog |
| `customer-ejb.jar` | customer, contactinfo, address, creditcard | 6 CMP entities | Customer → Account (ContactInfo → Address, CreditCard) and Profile |
| `signon-ejb.jar` | signon | CMP entity + stateless SB | User (userName, password) and authenticate/createUser |
| `uidgen-ejb.jar` | uidgen | CMP entity + stateless SB | Order ID counter |
| `asyncsender-ejb.jar` | asyncsender | Stateless SB | JMS send to OPC |

### Bundled libraries (not EAR modules)
- **purchaseorder + lineitem:** value classes and DTDs only. The PO and LineItem EJBs are deployed by OPC.
- **xmldocuments, servicelocator, util/tracer.**
- **JSTL 1.0.**

### Request path
Browser → EncodingFilter → SignOnFilter → MainServlet → RequestProcessor → HTMLAction → Event → ShoppingWebController (`synchronized`) → ShoppingControllerEJB → StateMachine → EJBAction → components → ScreenFlowManager → TemplateServlet → template.jsp + screen parts.

## 3. User-facing flows
The links below are cited in [petstore-webapp.md](petstore-webapp.md), [signon.md](signon.md), [cart.md](cart.md) and [purchaseorder.md](purchaseorder.md).

| Flow | Trace (request → action/event → screen) |
|---|---|
| **Browse** | `main.screen` (image map) → `category.screen?category_id=X[&start&count]` → `product.screen?product_id=Y` → `item.screen?item_id=Z`.<br>• There are no actions; TemplateServlet renders the JSPs.<br>• JSPs read through the session-scoped `CatalogHelper` (fast lane to `GenericCatalogDAO`).<br>• The sidebar lists 5 categories.<br>• Paging defaults to `count=2`. |
| **Search** | The banner form submits `keywords` to `search.screen`.<br>• `search.jsp` calls `CatalogHelper.searchItems`, which does an OR of `lower(name/catid/descn) like %kw%` across keywords.<br>• Results are paged and each has an "Add to Cart" link. |
| **Sign in** | "Sign in" → `signon_welcome.screen` (protected). SignOnFilter stores `j_signon_original_url` and forwards to `signon.screen`.<br>• The form POSTs to `j_signon_check` → `SignOnEJB.authenticate`.<br>• **Success:** session gets `j_signon=true`, then redirect to the original URL. `SignOnNotifier` fires `SignOnEvent` → `SignOnEJBAction` (sets the facade userId and the locale from the profile) and puts the customer in the session.<br>• **Failure:** redirect to `signon_error.screen`.<br>• Optional `bp_signon` remember-username cookie (31 days). |
| **Sign up** | The `signon.jsp` new-user form → `createuser.do` → `CreateUserHTMLAction` → `CreateUserEvent` → `CreateUserEJBAction` (creates User) → `create_customer.screen`.<br>• The form there → `createcustomer.do` → `CustomerHTMLAction(action=create)` → `CustomerEvent(CREATE)` → `CustomerEJBAction` (creates Customer/Account/Profile and copies fields). `doEnd` sets `j_signon=true`. `CreateUserFlowHandler` returns to the original URL.<br>• **Duplicate:** `DuplicateAccountException` → `duplicate_account.screen`. |
| **Cart** | `cart.do?action=purchase&itemId=` adds an item (qty set to 1).<br>`cart.do?action=remove&itemId=` removes it.<br>`cart.do?action=update&itemQuantity_<id>=n` updates quantities (≤0 or invalid removes the line).<br>All three go `CartHTMLAction` → `CartEvent` → `CartEJBAction` → `cart.screen`.<br>• `cart.jsp` shows the lines, the list price and a `double` subtotal formatted as currency.<br>• The cart is not protected and is kept across sign-on. |
| **Checkout** | `cart.jsp` "Check Out" → `enter_order_information.screen` (protected). Billing `_a` and shipping `_b` fields are pre-filled from the account; there are no card fields.<br>• POST `order.do` → `OrderHTMLAction`, which adds a hard-coded card → `OrderEvent` → `OrderEJBAction`:<br>  1. order ID = uidgen("1001")<br>  2. build `PurchaseOrder`<br>  3. send its XML to the OPC queue<br>  4. empty the cart<br>• Then `order_complete.screen` shows the order ID and email.<br>• **Empty cart:** `cart_empty_order_error.screen`. |
| **Account** | Banner "Account" → `customer.do` with no `action` (no event is fired) → `customer.screen` (protected), a read-only view.<br>• "Edit" → `update_customer.screen` → POST `customer.do?action=update` → `CustomerEvent(UPDATE)` → `CustomerEJBAction` → `customer.screen`. |
| **Sign off** | `signoff.do` → `SignOffHTMLAction`: invalidates the session, creates a new one that keeps the locale and has a fresh cart, fires `ChangeLocaleEvent` → `signoff.screen`. |
| **Change locale** | Banner flags → `changelocale.do?locale=en_US\|ja_JP\|zh_CN` → WAF `ChangeLocaleHTMLAction` (sets the session locale) → `ChangeLocaleEvent` → petstore `ChangeLocaleEJBAction` (sets the cart locale) → `ClientStateFlowHandler` returns `referring_screen`. |
| **Populate (admin/demo)** | `index.jsp` → `populating.jsp?forcefully=` → `/Populate`: drops and recreates the catalog tables when they are missing or when forced, then loads users, customers and the catalog. |

**Protected resources** (`P/docroot/WEB-INF/signon-config.xml:50-79`):
- `customer.screen`
- `customer.do`
- `enter_order_information.screen`
- `signon_welcome.screen`

## 4. Data model

| Table | Owner | Created by | Key columns |
|---|---|---|---|
| `category`, `category_details` | catalog (read) | PopulateServlet (`P/docroot/populate/PopulateSQL.xml:45-172`) | `catid`; details keyed by (`catid`, `locale`) |
| `product`, `product_details` | catalog | PopulateServlet | `productid` → `catid`; details keyed by (`productid`, `locale`) |
| `item`, `item_details` | catalog | PopulateServlet | `itemid` → `productid`; details keyed by (`itemid`, `locale`); `listprice` and `unitcost` are `decimal(10,2)`; `attr1..5` |
| `UserEJBTable` | signon | RI CMP on deploy (`P/sun-j2ee-ri.xml:416-421`) | PK `userName`; `password` stored in plaintext |
| `CustomerEJBTable` | customer | RI CMP | PK `userId` (= `userName`) → account, profile |
| `AccountEJBTable`, `ProfileEJBTable`, `ContactInfoEJBTable`, `AddressEJBTable`, `CreditCardEJBTable` | customer | RI CMP | Container PKs (`__PMPrimaryKey`); 1:1 links; all VARCHAR(255) |
| `CounterEJBTable` | uidgen | RI CMP | PK `name` (prefix); `counter` INTEGER; dropped on undeploy |

- **Relationships:**
  - Category 1–N Product 1–N Item. Each has locale-keyed details.
  - User ↔ Customer share the same ID string. There is no foreign key between them.
  - Customer 1–1 Account, Customer 1–1 Profile.
  - Account 1–1 ContactInfo 1–1 Address.
  - Account 1–1 CreditCard.
- **Not stored by petstore:** orders, line items, inventory.
- **The cart** exists only in memory, in a stateful bean held by the session.
- **Seed data** (`P/docroot/populate/Populate-UTF8.xml`):
  - 5 categories, 16 products, 28 items (EST-1..28).
  - 3 locales (`en_US`, `ja_JP`, `zh_CN`) with per-locale prices and currency. EST-15 has no ja_JP row.
  - 4 demo users and customers: `j2ee`, `j2ee-ja`, `shopper`, `j2ee-zh`.
- **Order IDs** are `"1001"` concatenated with the counter (`10011`, `10012`, …).

## 5. Out-of-process integrations

| Integration | Direction | Detail | Evidence |
|---|---|---|---|
| OPC order queue | petstore → OPC | JMS `TextMessage`, PurchaseOrder 1.1 XML (DOCTYPE public ID `-//Sun Microsystems, Inc. - J2EE Blueprints Group//DTD PurchaseOrder 1.1//EN`), UTF-8, on queue `jms/opc/OrderQueue` through factory `jms/petstore/QueueConnectionFactory`. No message properties. Consumed by OPC `PurchaseOrderMDB`. Element tree is in [purchaseorder.md](purchaseorder.md). | `P/sun-j2ee-ri.xml:488-499`; `LS/components/asyncsender/src/com/sun/j2ee/blueprints/asyncsender/ejb/AsyncSenderEJB.java:68-90`; `LS/apps/opc/src/sun-j2ee-ri.xml:85-86` |
| Catalog SQL over HTTP | petstore → itself | `url/CatalogDAOSQLURL` points to `http://localhost:8000/petstore/CatalogDAOSQL.xml` | `P/sun-j2ee-ri.xml:57-60` |
| Database | petstore → Cloudscape | `jdbc/petstore/PetStoreDB` (RMI XA datasource set up by `setup.xml`), used for the catalog JDBC and all CMP | `P/sun-j2ee-ri.xml:49-56,360-366`; `legacy/petstore1.3.1_02/setup.xml:199-205` |
| JMS provider | J2EE RI | The queue and factory are created by `setup.xml` (j2eeadmin) | `setup.xml:107,156` |
| Links to other apps | UI only | `index.jsp` links to `/admin/`; `populating.jsp` chains to `//supplier/populating.jsp` | `P/docroot/index.jsp:85`; `P/docroot/populating.jsp:47` |

## 6. Where discovery differs from `docs/technology-guide.md`
These are not changed here. Per CLAUDE.md, they are listed for review.

| Guide statement | Discovery fact |
|---|---|
| i18n: "Resource bundles + locale-specific catalog data (e.g. English/Japanese)" | There are **no resource bundles**. There are 3 locales (en_US, ja_JP, **zh_CN**), each with its own screen-definition file and its own copy of every JSP. Catalog text and prices are stored per locale. |
| Money: "`float`/`double` _(confirm)_" | Confirmed, and **both are used**: `double` in the catalog and cart, `float` in the order total and line prices (AUD-45). |
| Password storage "Stored as entered _(confirm)_" | Confirmed: plaintext (AUD-13). |
| Database "Cloudscape _(confirm)_" | Confirmed: Cloudscape is the configured dialect (`param/CatalogDAODatabase=cloudscape`). Oracle SQL ships but is unused. |
| Authentication "Custom SignOn component … _(confirm)_" | Confirmed. In addition, a second sign-on path exists through customer creation (AUD-2). |
| Java "J2SE 1.3/1.4" | Documented as J2SE 1.4.1. `build.xml` sets no `source`/`target`. |
| Async hand-off "JMS queue send" | Confirmed. Petstore **does not persist the order**; the JMS message is its only record (AUD-32). |

## 7. Open questions
Each question names the files or audit rows involved. Most are for the Phase 2 interview.

### Scope and the OPC boundary
1. **Replacing the queue.** What replaces `jms/opc/OrderQueue`, now that OPC is out of scope (AUD-68)? Must the order XML (PurchaseOrder 1.1 DTD) remain an external contract?
2. **Persisting orders.** Should the migrated app persist orders? Legacy does not (AUD-32).
3. **Order ID format.** Must the order ID keep the `"1001"+n` string format when it moves to a DB sequence (AUD-34, [uidgen.md](uidgen.md))?

### Parity: keep the legacy quirk or fix it
4. **Hard-coded card.** Every order carries a hard-coded dummy card with type and expiry swapped. Keep it, or use the account's card (AUD-19)?
5. **Search case.** Search does not match upper-case keywords. Keep or fix (AUD-44)?
6. **Search price.** The search page shows unit cost while the cart charges list price. Keep or fix (AUD-46)?
7. **Cart line order.** It is undefined in legacy because it follows HashMap order. What should contract tests expect (AUD-48)?
8. **Catalog caching.** Should there be catalog caching (the legacy 5-minute fragment cache) or none (AUD-58)?
9. **Templates.** One template set with message bundles instead of per-locale JSP copies? The visible text would be kept (AUD-62).
10. **GET links.** Should state-changing GET links (add/remove cart, sign off) stay GET? This affects CSRF (AUD-22).
11. **Sign-up.** Two-step sign-up (User, then Customer) or atomic (AUD-39)?

### Proposed deviations (each needs an ADR if accepted)
12. Require sign-on for `order.do` and `update_customer.screen` (AUD-5, AUD-6).
13. Card data at rest and on screen: encrypt or store last-4, and mask the display (AUD-17, AUD-18).
14. General error handling: render `general_error` for unmapped failures, with no stack trace (AUD-11, AUD-51).
15. Password policy: minimum length and confirmation check (AUD-14). Lockout or rate limiting is out of scope unless added (AUD-15).

### Legacy behavior that cannot be confirmed from source
16. **JMS transaction.** Did the J2EE RI enlist the JMS send in the JTA transaction, which would make the hand-off atomic with checkout (AUD-30)?
17. **Empty-cart checkout.** Does an empty-cart checkout commit the counter increment, leaving an ID gap (AUD-33)?
18. **Unmapped errors.** What did users see for unmapped errors? The RI default error page applies, because `web.xml` has no `error-page` and the `error.screen` mapping is broken (AUD-51).
19. **Missing required fields.** What did users see when required order or customer fields were missing? Most likely an HTTP 500 from an NPE (AUD-40).
20. **Unknown item ID.** What does the cart render after `cart.do?action=purchase` with an unknown item ID? Most likely an NPE that discards the cart bean (AUD-43).
21. **Item EST-15 in Japanese.** What does the ja_JP item page render for EST-15 (`getItem` returns null)?
22. **Exact XML output.** The whitespace, XML declaration and `Float.toString` output of the order XML depend on the RI's JAXP Transformer. No sample message exists in the repo.
23. **Sign-on with no saved URL.** What does `j_signon_check` do without a saved original URL? It calls `sendRedirect(null)` (`LS/components/signon/src/com/sun/j2ee/blueprints/signon/web/SignOnFilter.java:200-201`).
24. **Mismatched account values.** How does the edit screen render a card type or expiry year that is not among its options? The create and edit screens use different values: "Meow Club" vs "Meow Card", and different year ranges ([customer.md](customer.md)).
