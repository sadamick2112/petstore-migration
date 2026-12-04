# Discovery: cart

> Facts only, from static reading of the legacy source. Line references were spot-checked against the source.
> Path abbreviations:
> - `LS` = `legacy/petstore1.3.1_02/src`
> - `PS` = `LS/apps/petstore/src`
> - `CB` = `LS/components/cart/src/com/sun/j2ee/blueprints/cart`

## 1. Responsibility
- The cart is a **stateful session EJB**. For each user it holds an in-memory map of itemId to quantity. It supports add, delete, update quantity, empty, count and subtotal (`CB/ejb/ShoppingCartLocal.java:49-75`; `LS/components/cart/src/ejb-jar.xml:44-53`).
- Item details and prices are not stored in the cart. They are read from the catalog each time the cart is read (`CB/ejb/ShoppingCartLocalEJB.java:83-109`).

## 2. Classes and behavior

| Class | Kind | Facts |
|---|---|---|
| `ShoppingCartLocal` | local interface | Methods: `addItem(String)`, `setLocale(Locale)`, `Collection getItems()`, `deleteItem(String)`, `updateItemQuantity(String,int)`, `Double getSubTotal()`, `Integer getCount()`, `empty()` (`CB/ejb/ShoppingCartLocal.java:54-75`) |
| `ShoppingCartLocalHome` | local home | `create()` only. A `create(HashMap)` variant is commented out (`CB/ejb/ShoppingCartLocalHome.java:49-56`) |
| `ShoppingCartLocalEJB` | bean | Fields: `HashMap cart` and `Locale locale = Locale.US` (62-66). `ejbCreate` creates the map (150-152). The lifecycle callbacks are empty (154-160) |
| `CartItem` | value object | Fields: `itemId`, `productId`, `category`, `name`, `attribute`, `int quantity`, `double unitCost`. `getTotalCost()` returns `quantity*unitCost` (`CB/model/CartItem.java:46-97`) |
| `ShoppingCartModel` | value object | A grep of `LS` finds **no references** to it (`CB/model/ShoppingCartModel.java:49-95`) |

### Behavior in `ShoppingCartLocalEJB.java`

**Add item**
- `addItem(id)` calls `cart.put(id, 1)`. If the item is already in the cart, its quantity is **reset to 1**, not incremented (111-113).
- The item id is not checked against the catalog.
- There is an `addItem(String,int)` overload (115-117), but it is not on the local interface.

**Update quantity**
- `updateItemQuantity(id, q)` first removes the entry. It puts it back only if `q > 0`, so a quantity of 0 or less removes the line (123-127).
- If the id was not in the cart and `q > 0`, a new line is created.
- Web-tier parsing happens in `PS/com/sun/j2ee/blueprints/petstore/controller/web/actions/CartHTMLAction.java:110-117`. A non-numeric value or an int overflow becomes 0, which removes the line.
- The quantity text box has `maxlength="10"` (`PS/docroot/cart.jsp:80`). There is no server-side upper bound.

**Delete and empty**
- `deleteItem` calls `cart.remove` (119-121).
- `empty()` calls `cart.clear()` (146-148).

**Count**
- `getCount()` returns `cart.size()`, which is the **number of distinct items, not the total quantity** (129-131).

**Subtotal**
- `getSubTotal()` adds up `unitCost*quantity` as a primitive `double`, with no rounding (133-144).
- The page displays it with `<fmt:formatNumber type="currency">` after `<fmt:setLocale value="en_US"/>` (`PS/docroot/cart.jsp:47,97`).

**Item lookup** (`getItems()`)
1. It creates `new CatalogHelper(false)`, which goes through the Catalog EJB rather than the fast-lane DAO (85).
2. For each item it calls `catalog.getItem(key, locale)`.
3. It builds a `CartItem` whose unit cost is `Item.getListCost()` (the **list price**) (94-102).
4. If the catalog throws `CatalogException`, the exception is printed and that item is **silently left out** (104-106).
5. Items come back in `HashMap` iteration order, so the order is unspecified (88).

**Locale**
- `setLocale` changes the locale used for catalog lookups (76-78).
- It is called by `ChangeLocaleEJBAction` (`PS/.../controller/ejb/actions/ChangeLocaleEJBAction.java:62-66`).
- It is also called by `SignOnEJBAction`, using the profile's preferred language (`PS/.../controller/ejb/actions/SignOnEJBAction.java:85-91`).

### Lifecycle

**Creation**
- `ShoppingClientFacadeLocalEJB.getShoppingCart()` creates one cart per facade on first use and caches it (`PS/com/sun/j2ee/blueprints/petstore/controller/ejb/ShoppingClientFacadeLocalEJB.java:79,132-145`).
- The facade is reached through the stateful `ShoppingControllerEJB`, which is stored in the HTTP session.
- The cart's local reference is also stored in the session attribute `cart` (`PS/.../controller/web/PetstoreComponentManager.java:95-98,105-108,121-145`; `PS/.../util/PetstoreKeys.java:52`).

**Sign-on**
- The cart is **kept**. Only its locale is changed.
- The cart pages are not protected (`PS/docroot/WEB-INF/signon-config.xml:53,61,69,77`).

**Sign-off**
- The session is invalidated and a fresh cart is created. The old cart's contents are lost (`PS/.../controller/web/actions/SignOffHTMLAction.java:71-81`).

**Order** (see [purchaseorder.md](purchaseorder.md))
1. `OrderEJBAction` reads `getItems()`. If the list is empty it throws `ShoppingCartEmptyOrderException`.
2. Otherwise it converts each item into a `LineItem` with a `float` cost and line numbers "0", "1", …
3. It sends the order.
4. It then calls `cart.empty()`, even when the send failed and the error was caught and printed (`PS/.../controller/ejb/actions/OrderEJBAction.java:123-167`).

### Petstore-side cart classes

**`CartEvent`** (`PS/.../controller/events/CartEvent.java:55-136`)
- Action types: `ADD_ITEM=1`, `DELETE_ITEM=2`, `UPDATE_ITEMS=3`, `EMPTY=4`.

**`CartHTMLAction`** (`CartHTMLAction.java:82-123`) maps the `action` parameter to an event:

| `action` | Event | Lines |
|---|---|---|
| `purchase` | `ADD_ITEM(itemId)` | 91-94 |
| `remove` | `DELETE_ITEM(itemId)` | 95-98 |
| `update` | `UPDATE_ITEMS`, built from every `itemQuantity_<itemId>` parameter | 99-121 |
| missing or unknown | no event | — |

**`CartEJBAction`** (`PS/.../controller/ejb/actions/CartEJBAction.java:61-90`)
- Handles ADD, DELETE and UPDATE.
- It has **no case for `EMPTY`**, and nothing creates an EMPTY event.

## 3. Deployment descriptors

**`LS/components/cart/src/ejb-jar.xml`**
- `ShoppingCartEJB` is **Stateful**, with local interfaces only and container-managed transactions (47-54).
- `ejb-local-ref ejb/Catalog` links to `CatalogEJB` (56-62).
- Permissions are `<unchecked/>` (72-78).
- Every business method is **Required** (79-164).

**`PS/ejb-jar.xml`**
- `ShoppingControllerEJB` (Stateful) maps the env-entry `param/event/CartEvent` to `CartEJBAction` (77-81) and declares `ejb/ShoppingCart` (94-100).
- `ShoppingClientFacadeEJB` (Stateful) also declares `ejb/ShoppingCart` (142-165).
- `getShoppingCart` is Required (186-193).

**`PS/sun-j2ee-ri.xml`**
- JNDI name: `ejb/petstore/petstore/ShoppingCart`.
- `ejb/Catalog` maps to `ejb/petstore/catalog/Catalog` (566-578).

**Other wiring**
- `web.xml` declares an `ejb/ShoppingCart` local ref (`PS/docroot/WEB-INF/web.xml:233-239`).
- `PS/application.xml:56` includes the module `cart-ejb.jar`.

## 4. Tables & SQL
None. The cart is held in memory in the stateful bean. Item reads go through the catalog's `GenericCatalogDAO` (see [catalog.md](catalog.md)).

## 5. Messaging
None. The order built from the cart is sent by asyncsender (see [asyncsender.md](asyncsender.md)).

## 6. Screens & request mappings

**Mappings**
- `cart.do` runs `CartHTMLAction` and shows `cart.screen` (`PS/docroot/WEB-INF/mappings.xml:104-106`).
- `CartEvent` is dispatched to `CartEJBAction` (`mappings.xml:73-76`).

**Requests that reach `cart.do`**

| Request | Source |
|---|---|
| `cart.do?action=purchase&itemId=<id>` | "Add to Cart" links on `item.jsp:72-78`, `product.jsp:109-115` and `search.jsp:118-124` |
| `cart.do?action=remove&itemId=<id>` | `cart.jsp:71-77` |
| `cart.do?action=update&itemQuantity_<id>=n…` | The cart form. It has **no `method` attribute, so it submits as GET** (`cart.jsp:49-50,80-82,91`) |
| `cart.do` | The "Cart" link in the banner (`PS/docroot/banner.jsp:61-63`) |

**Screen `cart`** (`PS/docroot/WEB-INF/screendefinitions_en_US.xml:55-63`)
- Title "Cart", body `/cart.jsp`, plus `mylist.jsp` and `advice_banner.jsp`.
- ja and zh variants exist.

**`cart.jsp`**
- When the cart is empty it shows "Your Shopping Cart is Empty." (42-45).
- Otherwise each row shows a link to `item.screen?item_id=`, a Remove link, a quantity box and "@ unitCost" (59-87).
- Below the rows it shows "Total:" (93-98) and a "Check Out" link to `enter_order_information.screen`, which requires sign-on (106-108).

**Empty-cart error**
- `ShoppingCartEmptyOrderException` maps to `cart_empty_order_error.screen` (`mappings.xml:108`).
- That screen shows `cart_empty_order_error.jsp` with "The Shopping Cart is Empty and the order could not be placed." (`PS/docroot/cart_empty_order_error.jsp:44-53`).

## 7. Dependencies
- **Depends on:** catalog (`CatalogHelper`, `Item`, `CatalogException`, and the Catalog EJB ref).
- **Used by:**
  - `ShoppingClientFacadeLocalEJB`
  - `CartEJBAction`
  - `ChangeLocaleEJBAction`
  - `SignOnEJBAction`
  - `OrderEJBAction`
  - `PetstoreComponentManager`
  - JSPs, through the session attribute `cart`
- **lineitem:** the cart does not use it. Only `OrderEJBAction` converts `CartItem` to `LineItem` (`LS/components/lineitem/src/com/sun/j2ee/blueprints/lineitem/ejb/LineItem.java:53-74`). `LineItem` uses `float unitPrice`.

## 8. Unconfirmed / open questions
1. **Unknown itemId.** `GenericCatalogDAO.getItem` returns null when no row matches (`GenericCatalogDAO.java:294`), and `getItems()` does not check for null. Adding an unknown itemId could therefore cause an NPE every time the cart is rendered. This was not run.
2. **Event mappings.** `ChangeLocaleEvent` is mapped twice: to the WAF action in `PS/ejb-jar.xml:58-60` and to the petstore action in `mappings.xml:69-70`. Which mapping wins at runtime is not confirmed. See [waf.md](waf.md).
3. **Totals precision.** The cart subtotal is a `double` and the order total is a `float`, so the two can differ.
4. **Localized JSPs.** The ja and zh cart JSPs were not compared with the English ones.
