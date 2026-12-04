# Discovery: petstore web app (with encodingfilter and util/tracer)

> Facts only, from static reading of the legacy source. Line references were spot-checked against the source.
> `LS` = `legacy/petstore1.3.1_02/src`, `P` = `LS/apps/petstore/src`, `PC` = `P/com/sun/j2ee/blueprints/petstore`.
> The legacy descriptors and seed files contain demo credentials. Their locations are listed below; their values are not reproduced.

## 1. Responsibility and EAR structure
- This is the storefront application: "The BluePrints Petstore Built On top of the Web Application Framework" (`P/application.xml:45`).
- It provides the WAF web tier, an EJB-tier controller and facade, the JSP screens, and a database populate tool.
- It routes UI events to EJB actions. Those actions call catalog, cart, customer, signon, uidgen and asyncsender.

**EAR `PetStoreEAR`** (`P/application.xml:44-72`)

| Module | Type |
|---|---|
| petstore-ejb.jar | EJB |
| customer-ejb.jar | EJB |
| asyncsender-ejb.jar | EJB |
| cart-ejb.jar | EJB |
| signon-ejb.jar | EJB |
| uidgen-ejb.jar | EJB |
| catalog-ejb.jar | EJB |
| petstore.war | Web, context root **`petstore`** |

There is no purchaseorder (po) EJB module in the EAR.

**Packaging** (`P/build.xml`)
- The WAR is the WAF docroot (minus JSPs and `WEB-INF/*.xml`) plus the petstore docroot (172-178).
- It also contains the JSTL jars and `c.tld`/`fmt.tld` (193-196), the encodingfilter classes (198-200), and the signon web classes minus `CreateUserServlet` (202-208).
- `WEB-INF/lib` holds the client jars (211-218).
- The EJB jar manifest Class-Path lists the component client jars plus tracer, servicelocator and xmldocuments (`P/ejb-jar-manifest.mf:1-11`).

**Bundled components**
- **encodingfilter:** calls `request.setCharacterEncoding(encoding)`. The default field value is `"ASCII"`; the petstore configures `UTF-8` (`LS/components/encodingfilter/src/com/sun/j2ee/blueprints/encodingfilter/web/EncodingFilter.java:59-78`).
- **util/tracer:** `Debug.debuggingOn` is a compile-time `false`, so every call is a no-op (`LS/components/util/tracer/src/com/sun/j2ee/blueprints/util/tracer/Debug.java:46-79`).

## 2. Classes (`PC/**`)

**Web actions (`controller/web/actions`)**

| Class | Behavior |
|---|---|
| `CartHTMLAction` | Maps `action=purchase/remove/update` to a `CartEvent`. See [cart.md](cart.md). |
| `CreateUserHTMLAction` | Reads `j_username`, `j_password` and `j_password_2` (the confirmation is never compared). Puts the username in the session and returns `CreateUserEvent`. |
| `CustomerHTMLAction` | Builds a `CustomerEvent` for create or update. On create, `doEnd` sets `j_signon=true`. See [customer.md](customer.md). |
| `OrderHTMLAction` | Builds `OrderEvent(billTo=_a, shipTo=_b, hard-coded CreditCard)`. Puts `orderresponse` on the request. See [purchaseorder.md](purchaseorder.md). |
| `SignOffHTMLAction` | Invalidates the session and opens a new one that keeps the locale. Re-initializes the component manager and returns `ChangeLocaleEvent`. |

**EJB actions (`controller/ejb/actions`)**

| Class | Behavior |
|---|---|
| `CartEJBAction` | Applies add, delete and update to the cart. |
| `ChangeLocaleEJBAction` | Sets the LOCALE attribute on the state machine and calls `cart.setLocale`. |
| `CreateUserEJBAction` | Creates the signon user, then sets the facade userId. Any failure becomes `DuplicateAccountException`. |
| `CustomerEJBAction` | Creates or updates the customer tree. |
| `OrderEJBAction` | Allocates an order id, builds the purchase order, sends it, empties the cart. See [purchaseorder.md](purchaseorder.md). |
| `SignOnEJBAction` | Sets the facade userId and the locale from the profile. |

**Events**
- `CartEvent` (ADD=1, DELETE=2, UPDATE=3, EMPTY=4).
- `CreateUserEvent`. Its **`toString()` includes the password** (`PC/controller/events/CreateUserEvent.java:66-69`).
- `CustomerEvent` (UPDATE=1, CREATE=2), `OrderEvent`, `OrderEventResponse(orderId, email)` and `SignOnEvent`.

**Exceptions**
- `DuplicateAccountException` and `ShoppingCartEmptyOrderException` (both `EventException`).
- `MissingFormDataException` (`HTMLActionException`).

**Controller and facade (`controller/ejb`)**
- `ShoppingControllerEJB` (stateful; extends the WAF controller).
- `ShoppingClientFacadeLocalEJB` (stateful). It holds the userId, customer and cart. `getCustomer` throws `GeneralFailureException` if the userId is null (`PC/controller/ejb/ShoppingClientFacadeLocalEJB.java:79-145`).

**Web-tier helpers (`controller/web`)**
- `PetstoreComponentManager`: a session listener. It creates the controller, caches it in the session, and puts `cart` in the session.
- `SignOnNotifier`: see [signon.md](signon.md).
- `ShoppingWebController`: one instance for the whole application, with `synchronized handleEvent`.
- `BannerHelper`: maps a category to a banner image.
- `CreateUserFlowHandler`.

**Utilities**
- `JNDINames` and `PetstoreKeys` (`cart`, `customer`, `orderresponse`, `missing_form_data_exception`, `shoppingClientFacade`).

**Populate tool (`tools/populate`)**
- `PopulateServlet` and `CatalogPopulator`, which has **hard-coded `USER`/`PASSWORD` constants that are never used** (`CatalogPopulator.java:50-51`).
- Category, Product and Item populators (catalog rows via JDBC).
- Customer, Account, Profile, ContactInfo, Address, CreditCard and User populators (via CMP homes).
- `XMLDBHandler`, `PopulateUtils` (`RmiJdbc.RJDriver`) and `PopulateException`.

## 3. Deployment descriptors

### `P/docroot/WEB-INF/web.xml` (Servlet 2.3)

**Filters**, applied in mapping order:
1. `EncodingFilter` (`encoding=UTF-8`) on `/*` (48-57, 69-72).
2. `SignOnFilter` on `/*` (60-65, 75-78).

**Listeners:** `PetstoreComponentManager` (82-84) and `SignOnNotifier` (87-89).

**Servlets and mappings**

| Servlet | Init params | Load order | Mapped to |
|---|---|---|---|
| `MainServlet` | `default_locale=en_US` | 3 | `*.do` |
| `TemplateServlet` | `locales=en_US,ja_JP,zh_CN`, `default_locale=en_US` | 2 | `*.screen` |
| `PopulateServlet` | `PopulateSQL`, `PopulateData`, `Database=cloudscape` | — | `/Populate` |

Sources: 91-138 for the servlets, 142-158 for the mappings.

**Session and welcome page:** session-timeout **15** minutes (161-163); welcome file `index.jsp` (165-167).

**Catalog fast-lane resources and env-entries** (169-197): see [catalog.md](catalog.md).

**Other env-entries**
- `param/ComponentManager = PetstoreComponentManager`
- `param/WebController = ShoppingWebController`

Source: 202-215.

**ejb-local-refs:** ShoppingController, ShoppingClientFacade, ShoppingCart and SignOn. For the populate tool also Customer, Account, Profile, ContactInfo, CreditCard, Address and User (217-300).

**Absent elements:** `error-page`, `security-constraint`, `login-config`, `transport-guarantee` and `taglib`.

### `P/ejb-jar.xml`
- `ShoppingControllerEJB` is stateful with CMT (49-56).
- Its `param/event/*` env-entries map events to actions (57-86). The ChangeLocale entry points at the **WAF** action, not the petstore one.
- `ShoppingClientFacadeEJB` is stateful (142-149).
- Every method is `<unchecked/>` and **Required** (171-252).

### `P/sun-j2ee-ri.xml`
- Context root `petstore` (47-48). `rolemapping` is empty (45).
- JNDI bindings follow the pattern `ejb/petstore/<module>/<Bean>`.
- Every CMP bean uses the datasource `jdbc/petstore/PetStoreDB`.
- JMS: `jms/AsyncSenderQueue` maps to `jms/opc/OrderQueue` (488-498).
- `url/CatalogDAOSQLURL` maps to `http://localhost:8000/petstore/CatalogDAOSQL.xml` (57-60).

**Inline demo credentials** are present here:
- DB `default-resource-principal` at 52-55, 362-365, 460-463, 512-515 and 662-665.
- JMS principal at 491-494.

### `P/docroot/WEB-INF/signon-config.xml`
See [signon.md](signon.md).

## 4. Tables & SQL (app level)

**Catalog DDL and runtime SQL:** see [catalog.md](catalog.md). The CMP tables are in the component docs.

**PopulateServlet** (`PC/tools/populate/PopulateServlet.java`)
- `doGet` calls `doPost` (104-108).
- It **invalidates the caller's session** (116).
- If the data check fails, or if `forcefully=true`, it **drops and recreates the catalog tables** (152-163).
- It then loads users, customers and the catalog from `Populate-UTF8.xml` through chained SAX filters.
- It redirects to the `success_page`, `error_page` or `Referer` taken from the request (111-131, 188-196).

**Entry point**
- `index.jsp` links to `populating.jsp?forcefully=false|true` (77-80).
- `populating.jsp` meta-refreshes to `Populate?success_page=//supplier/populating.jsp…`. It echoes the `forcefully` parameter **unescaped** (47).

**Seed data** (`P/docroot/populate/Populate-UTF8.xml`)

| Entity | Count |
|---|---|
| Users | 4 (`j2ee`, `j2ee-ja`, `shopper`, `j2ee-zh`) |
| Customers (each with Account, Profile, ContactInfo and CreditCard) | 4 |
| Categories | 5 (×3 locales) |
| Products | 16 (×3 locales) |
| Items | 28 |
| ItemDetails | 83: en 28, ja 27, zh 28 |

- Users are at 72-85, with demo passwords at lines 74, 77, 80 and 83. Customers are at 86-203. The catalog is at 204-1198.
- PreferredLanguage values: `j2ee` en_US, `j2ee-ja` ja_JP, `shopper` en_US, `j2ee-zh` zh_CN.
- The DTDs are in `P/docroot/populate/dtds/` (15 files).

## 5. Messaging
Orders are sent as XML over `jms/opc/OrderQueue`. See [asyncsender.md](asyncsender.md) and [purchaseorder.md](purchaseorder.md).

## 6. Screens & request mappings

### URL mappings (`P/docroot/WEB-INF/mappings.xml`)

| URL | Web action | Flow handler | Sign-on required | Next screen | Lines |
|---|---|---|---|---|---|
| `order.do` | `OrderHTMLAction` | – | no (the form screen before it is protected) | `order_complete.screen` | 78-80 |
| `signoff.do` | `SignOffHTMLAction` | – | no | `signoff.screen` | 82-84 |
| `createuser.do` | `CreateUserHTMLAction` | – | no | `create_customer.screen` | 86-88 |
| `createcustomer.do` | `CustomerHTMLAction` | `CreateUserFlowHandler` (returns to the original URL) | no | flow-determined | 90-93 |
| `customer.do` | `CustomerHTMLAction` | – | **yes** | `customer.screen` | 95-97 |
| `changelocale.do` | WAF `ChangeLocaleHTMLAction` | WAF `ClientStateFlowHandler` | no | flow-determined (`referring_screen`) | 99-102 |
| `cart.do` | `CartHTMLAction` | – | no | `cart.screen` | 104-106 |

**Event mappings** (43-76)

| Event | EJB action |
|---|---|
| Order | `OrderEJBAction` |
| SignOn | `SignOnEJBAction` |
| **SignOff** | **`SignOffEJBAction`**. Neither the event class nor the action class exists anywhere in the tree. |
| CreateUser | `CreateUserEJBAction` |
| Customer | `CustomerEJBAction` |
| WAF `ChangeLocaleEvent` | **petstore** `ChangeLocaleEJBAction` |
| Cart | `CartEJBAction` |

**Exception mappings** (108-110)

| Exception | Screen |
|---|---|
| `ShoppingCartEmptyOrderException` | `cart_empty_order_error.screen` |
| `DuplicateAccountException` | `duplicate_account.screen` |
| `petstore.controller.exceptions.GeneralFailureException` | `error.screen` |

The last mapping cannot work. That class does not exist (the real one is `waf.exceptions.GeneralFailureException`), and no `error` screen is defined.

**Other entry points**
- Any `*.screen` URL is rendered directly by `TemplateServlet`.
- `j_signon_check` is handled by the sign-on filter.
- `/Populate` goes to `PopulateServlet`.

### Screens (`screendefinitions_en_US.xml`, 19 screens, template `/template.jsp`)
Every screen has banner `/banner.jsp`, sidebar `/sidebar.jsp` and footer `/footer.jsp`.

| Screen (line) | Title | Body | Extra parts |
|---|---|---|---|
| main (45) | Welcome to the BluePrints Petstore | /main.jsp | mylist, advicebanner |
| cart (55) | Cart | /cart.jsp | mylist, advicebanner |
| category (65) | Items | /category.jsp | mylist |
| product (74) | Product | /product.jsp | mylist |
| item (83) | Item | /item.jsp | mylist |
| update_customer (92) | Update Account | /edit_customer.jsp | mylist |
| search (101) | Search | /search.jsp | mylist |
| create_customer (110) | Create Customer | /create_customer.jsp | mylist |
| order_complete (119) | Order Placed | /order_completed.jsp | mylist |
| customer (128) | Customer | /customer.jsp | mylist |
| enter_order_information (137) | Enter Order Information | /enter_order_information.jsp | – |
| signoff (145) | Sign Off | /signoff.jsp | – |
| signon_welcome (153) | Welcome | /main.jsp | mylist |
| signon (162) | Sign On | /signon.jsp | – |
| duplicate_account (170) | Duplicate Account | /duplicate_account.jsp | – |
| signon_create (178) | Create Sign On | /create_user.jsp (**the file does not exist**) | – |
| signon_error (186) | Sign On Error | /signon_failed.jsp | – |
| cart_empty_order_error (194) | Cart Empty Error | /cart_empty_order_error.jsp | – |
| general_error (202) | General Error | /general_error.jsp | – |

**ja_JP and zh_CN screen definitions**
- They define the same 19 screens and use the `/ja/...` or `/zh/...` JSP copies. Templates are `/ja/template.jsp` and `/zh/template.jsp`.
- Exceptions to that:
  - `main` and `signon_welcome` use the non-localized `/main.jsp`.
  - The non-localized `/advice_banner.jsp` is used everywhere.
- ja titles are partly English. zh titles are all localized.

### JSPs (en_US)

| JSP | Purpose |
|---|---|
| `template.jsp` | Layout. Content type UTF-8. |
| `banner.jsp` | Logo, search form, Account, Cart, Sign in/out, and links to `changelocale.do?locale=en_US/ja_JP/zh_CN`. |
| `sidebar.jsp` | Category list, cached. |
| `main.jsp` | Home image map. |
| `category.jsp` | Paged product list. |
| `product.jsp` | Paged item list. |
| `item.jsp` | Item detail. |
| `search.jsp` | Search results. |
| `cart.jsp` | Cart. |
| `mylist.jsp` | Favourite-category products. |
| `advice_banner.jsp` | Category banner. |
| `signon.jsp` | Sign-on and new-user forms. |
| `signon_failed.jsp` | Sign-on failure. |
| `signoff.jsp` | Signed-off message. |
| `create_customer.jsp` | New customer form. |
| `customer.jsp` | Account view. |
| `edit_customer.jsp` | Account edit form. |
| `enter_order_information.jsp` | Billing and shipping form. |
| `order_completed.jsp` | Order confirmation (order id and email). |
| `cart_empty_order_error.jsp` | Empty-cart error. |
| `duplicate_account.jsp` | Duplicate-account error. |
| `general_error.jsp` | Shows `exception.getMessage()` unescaped and **prints the full stack trace** (51-75). |
| `footer.jsp` | Footer. |
| `index.jsp` | Landing page: populate links, enter link, link to `/admin/`. |
| `populating.jsp` | Redirects to `/Populate`. |

- `ja/` and `zh/` each hold 21 localized copies.
- There are 42 images in `P/docroot/images`.

### Internationalization
- There are **no `.properties` resource bundles**. Each locale has its own screen definitions, its own JSP copies, and its own catalog rows.
- The locale is resolved by `TemplateServlet` (request parameter `locale`, then the session LOCALE, then the default).
- `changelocale.do` stores the locale in the session and updates the cart locale.
- Sign-on and customer create/update set the locale from the profile's preferred language.
- Sign-off carries the locale over to the new session.

## 7. Dependencies
- **Components:** WAF, signon, catalog, cart, customer, uidgen, asyncsender, purchaseorder (client jar), xmldocuments, servicelocator, encodingfilter and tracer.
- **JSTL 1.0:** `LS/lib/jstl` (`P/build.xml:193-196`).
- **J2EE RI 1.3:** deploytool and verifier, with a Cloudscape database.
- **Links into out-of-scope apps:**
  - `populating.jsp` chains to `//supplier/populating.jsp`.
  - `index.jsp` links to `/admin/`.

## 8. Unconfirmed / open questions
1. **ChangeLocale action.** Which `ChangeLocaleEJBAction` runs? `StateMachine` routes on the class name that `RequestProcessor` sets from `mappings.xml` (`LS/waf/src/controller/com/sun/j2ee/blueprints/waf/controller/web/RequestProcessor.java:135-138`), so the petstore action is the effective one. The `param/event/*` env-entries appear to be unused (no caller of `getEventName`).
2. **SignOff event mapping.** The phantom SignOff mapping looks harmless at runtime, because `signoff.do` raises `ChangeLocaleEvent`. Not confirmed by running.
3. **General failures.** What users actually saw on a general failure is unknown, because the mapping is broken and web.xml has no `error-page`. It depends on the RI's default error page.
4. **`signon_create` screen.** It is unreachable: there are no references to `signon_create.screen`.
5. **Oracle SQL.** The oracle SQL variants were not compared with the cloudscape ones line by line.
