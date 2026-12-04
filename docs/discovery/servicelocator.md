# Discovery: servicelocator

> These are facts only, taken from a static reading of the legacy source. `LS` = `legacy/petstore1.3.1_02/src`.
> The line references were spot-checked against the source.

## 1. Responsibility
- This component implements the J2EE Service Locator pattern. It wraps JNDI lookups of EJB homes, JMS factories and destinations, DataSources, URLs and env-entries (`LS/components/servicelocator/src/com/sun/j2ee/blueprints/servicelocator/ejb/ServiceLocator.java:56-59`).
- There are two variants:
  - **EJB tier.** A plain class with no cache.
  - **Web tier.** A cached singleton. Its Javadoc says it is "intended to be used on the web tier and not on the ejb tier" (`.../web/ServiceLocator.java:59-66`).
- Ant builds it into a plain `servicelocator.jar` (`LS/components/servicelocator/src/build.xml:65,83-91,97`). There is no deployment descriptor.

## 2. Classes
Package root: `LS/components/servicelocator/src/com/sun/j2ee/blueprints/servicelocator/`.

### `ServiceLocatorException`
- A checked exception that wraps an inner exception (lines 46-76).
- `getRootCause()` unwraps nested instances (lines 92-97).

### `ejb.ServiceLocator` (EJB tier)
- It has an instance field `InitialContext ic` (line 62).
- It also declares `private static ServiceLocator me` (line 64), but that field is never assigned.
- Each instance gets a new `InitialContext` from the public constructor (lines 66-74).
- There is **no cache and no synchronization**. Every call performs a lookup, and callers create a new instance each time they need one.
- Lookup methods:

| Method | Lines |
|---|---|
| `getLocalHome` | 83-93 |
| `getRemoteHome` (uses `PortableRemoteObject.narrow`) | 101-113 |
| `getQueueConnectionFactory` | 119-130 |
| `getQueue` | 136-146 |
| `getTopicConnectionFactory` | 152-162 |
| `getTopic` | 168-178 |
| `getDataSource` | 184-194 |
| `getUrl` | 200-211 |
| `getBoolean` | 217-227 |
| `getString` | 233-243 |

- Each method wraps any exception in `ServiceLocatorException`.

### `web.ServiceLocator` (web tier)
- It has three fields: `InitialContext ic`, `Map cache` and `static ServiceLocator me` (lines 69-72).
- **Eager singleton.** A static initializer runs `me = new ServiceLocator()`. If that throws, the error is only printed to `System.err`, `me` stays null, and `getInstance()` returns null (lines 74-81, 94-96).
- The cache is `Collections.synchronizedMap(new HashMap())` (line 86).
- **Cached by JNDI name:**

| Method | Lines |
|---|---|
| `getLocalHome` | 106-121 |
| `getRemoteHome` | 129-147 |
| `getQueueConnectionFactory` | 153-169 |
| `getQueue` | 175-191 |
| `getTopicConnectionFactory` | 198-213 |
| `getTopic` | 219-234 |
| `getDataSource` | 240-255 |

- **Not cached:** `getUrl` (261-272), `getBoolean` (278-288) and `getString` (294-304).
- **Thread safety:**
  - Each individual map operation is synchronized.
  - The sequence `containsKey` → `lookup` → `put` is not atomic (for example lines 109-114).
  - The shared `InitialContext` is used without any synchronization.

## 3. JNDI names petstore resolves

Abbreviations used in the table:
- **PS-EJB** = `LS/apps/petstore/src/ejb-jar.xml`
- **WEB** = `LS/apps/petstore/src/docroot/WEB-INF/web.xml`
- **RI** = `LS/apps/petstore/src/sun-j2ee-ri.xml`

| JNDI name | Kind / locator | Looked up in | Bound in |
|---|---|---|---|
| `java:comp/env/ejb/ShoppingController` | local home / web SL | `LS/apps/petstore/src/com/sun/j2ee/blueprints/petstore/controller/web/PetstoreComponentManager.java:128-129` | WEB:218-222; RI:528-529 → `ejb/petstore/petstore/ShoppingController` |
| `java:comp/env/ejb/ShoppingClientFacade` | local home / EJB SL | `.../petstore/controller/ejb/ShoppingControllerEJB.java:81-83` | PS-EJB:103-107; RI:539-540 |
| `java:comp/env/ejb/Customer` | local home / EJB SL | `.../controller/ejb/ShoppingClientFacadeLocalEJB.java:109-110,120-121` | PS-EJB:152-156; RI:556-557 |
| `java:comp/env/ejb/ShoppingCart` | local home / EJB SL | `ShoppingClientFacadeLocalEJB.java:135-136` | PS-EJB:160-164; RI:560-561 |
| `java:comp/env/ejb/SignOn` | local home / EJB SL | `.../controller/ejb/actions/CreateUserEJBAction.java:85-86` | PS-EJB:132-136; RI:543-544 |
| `java:comp/env/ejb/UniqueIdGenerator` | local home / EJB SL | `.../controller/ejb/actions/OrderEJBAction.java:101-103` | PS-EJB:112-116. There is no RI ejb-ref mapping (RI:527-550). The ref is resolved by `ejb-link`. |
| `java:comp/env/ejb/AsyncSender` | local home / EJB SL | `OrderEJBAction.java:148-150` | PS-EJB:122-126; RI:547-548 |
| `java:comp/env/ejb/Catalog` | local home / EJB SL | `LS/components/catalog/src/com/sun/j2ee/blueprints/catalog/client/CatalogHelper.java:340-341`. Only reached when `useFastLane=false`, i.e. from the cart. | `LS/components/cart/src/ejb-jar.xml:57-61`; RI:572-574 |
| `java:comp/env/ejb/Address` | local home / EJB SL | `LS/components/contactinfo/src/com/sun/j2ee/blueprints/contactinfo/ejb/ContactInfoEJB.java:83-85,119-121` | `LS/components/customer/src/ejb-jar.xml:178-182`; RI:190-192 |
| `java:comp/env/jms/QueueConnectionFactory` | JMS factory / EJB SL | `LS/components/asyncsender/src/com/sun/j2ee/blueprints/asyncsender/ejb/AsyncSenderEJB.java:60-61` | asyncsender `ejb-jar.xml:59-60`; RI:488-490 → `jms/petstore/QueueConnectionFactory` |
| `java:comp/env/jms/AsyncSenderQueue` | JMS queue / EJB SL | `AsyncSenderEJB.java:62` | asyncsender `ejb-jar.xml:65-66`; RI:497-498 → `jms/opc/OrderQueue` |
| `java:comp/env/jdbc/CatalogDB` | DataSource / EJB SL | `LS/components/catalog/src/com/sun/j2ee/blueprints/catalog/dao/CloudscapeCatalogDAO.java:116-117`. This DAO is not selected. | WEB:173-174; RI:50-51,510-511 → `jdbc/petstore/PetStoreDB` |
| `java:comp/env/param/WebController` | String env-entry / web SL | `LS/waf/src/controller/com/sun/j2ee/blueprints/waf/controller/web/DefaultComponentManager.java:82` | WEB:212-214 |
| `java:comp/env/ejb/EJBController` | local home / web SL | `DefaultComponentManager.java:98` | **No binding in petstore.** Petstore uses `getShoppingController` instead (`ShoppingWebController.java:95,106`). |

**Lookups that bypass ServiceLocator.** These use a raw `InitialContext`:
- `SignOnFilter.java:212-213`
- `SignOnEJB.java:55,61`
- `CustomerEJB.java:76-81`
- `AccountEJB.java:83-87`
- `UniqueIdGeneratorEJB.java:58-59`
- `CatalogDAOFactory.java:57-58`
- `GenericCatalogDAO.java:91-93,130-131`

**Unused JNDI name.** `java:comp/env/ejb/catalog/useCatalogEJB` is declared at `LS/components/catalog/src/com/sun/j2ee/blueprints/catalog/util/JNDINames.java:65-66` and is not referenced anywhere.

## 4. Tables & SQL
None.

## 5. Messaging (lookups only)
- AsyncSenderEJB looks up the queue connection factory and the queue (`AsyncSenderEJB.java:60-62`).
- No topic lookups exist in the petstore bundle.

## 6. Screens & request mappings
None directly. Two web-tier classes use the locator:
- `PetstoreComponentManager` is a `web.xml` listener (WEB:83). It uses the web locator on `sessionCreated` (`PetstoreComponentManager.java:86-88,103-106,125-130`).
- Catalog JSPs use `CatalogHelper()` with `useFastLane=true` (`CatalogHelper.java:89-91`), so they do not use the locator.

## 7. Dependencies
- **Depends on:** J2EE APIs only (`build.xml:68,71`).
- **Used by the EJB-tier locator** (one new instance per call):
  - `ShoppingControllerEJB`
  - `ShoppingClientFacadeLocalEJB`
  - `CreateUserEJBAction`
  - `OrderEJBAction`
  - `AsyncSenderEJB`
  - `CatalogHelper`
  - `CloudscapeCatalogDAO`
  - `ContactInfoEJB`
  - `PurchaseOrderEJB` (OPC-deployed)
- **Used by the web-tier locator:** `PetstoreComponentManager` and WAF `DefaultComponentManager`.
- Non-petstore apps (opc, supplier, admin) also use it.

## 8. Unconfirmed / open questions
1. **`ejb/UniqueIdGenerator` binding.** This ref has no RI mapping. It is not confirmed that the RI resolves local refs by `ejb-link` alone.
2. **`DefaultComponentManager.getEJBController`.** It is not confirmed whether any petstore runtime path calls it.
3. **`getBoolean` null unboxing.** `getBoolean` unboxes its result outside the try block, so a null lookup result would throw an NPE. It is not confirmed whether that can happen.
