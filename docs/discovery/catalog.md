# Discovery: catalog

> Facts only, from static reading of the legacy source. Line references were spot-checked against the source.
> Path abbreviations:
> - `LS` = `legacy/petstore1.3.1_02/src`
> - `C` = `LS/components/catalog/src/com/sun/j2ee/blueprints/catalog`
> - `P` = `LS/apps/petstore/src`

## 1. Responsibility
- Read-only access to a three-level catalog: Category, then Product, then Item. Text and prices are localized. It supports paged listing and keyword search (`C/dao/CatalogDAO.java:57-79`).
- There are two read paths. `CatalogHelper.useFastLane` chooses between them (`C/client/CatalogHelper.java:66-91`):
  - **Fast Lane Reader:** the JSPs call the DAO directly. The no-arg constructor sets `useFastLane = true`.
  - **Stateless `CatalogEJB`:** the cart uses this path through `new CatalogHelper(false)`.
  - Both paths end at the same DAO.
- The catalog never writes. Its tables are created and seeded by the petstore `PopulateServlet` (section 4).

## 2. Classes

**EJB**
- `CatalogEJB` is a stateless, local-only bean (`C/ejb/CatalogEJB.java:61`; `LS/components/catalog/src/ejb-jar.xml:48-56`).
  - `ejbCreate` calls `CatalogDAOFactory.getDAO()`. Its business methods wrap `CatalogDAOSysException` in `EJBException` (65-149).
- `CatalogLocal` declares (`C/ejb/CatalogLocal.java:53-71`):
  - `getCategory(id, Locale)`
  - `getCategories(start, count, Locale)`
  - `getProducts(catId, start, count, Locale)`
  - `getProduct`
  - `getItems(productId, start, count, Locale)`
  - `getItem`
  - `searchItems(query, start, count, Locale)`

**DAOs**
- `CatalogDAOFactory` instantiates the class named by `java:comp/env/param/CatalogDAOClass` by reflection, creating a new instance on every call (`C/dao/CatalogDAOFactory.java:53-66`).
- `GenericCatalogDAO` is the **configured** DAO.
  - It looks up `url/CatalogDAOSQLURL` and `param/CatalogDAODatabase`. It then parses `CatalogDAOSQL.xml` with a validating SAX parser and keeps only the block for the configured database (`C/dao/GenericCatalogDAO.java:89-108,512-595`).
  - It assembles SQL from fragments. Every value is bound with `setString` on a scrollable, read-only `PreparedStatement` (410-438).
  - It obtains the DataSource through a raw `InitialContext` (128-136) and closes resources in `finally` (138-155).
  - It has a `main()` harness (597-630).
- `CloudscapeCatalogDAO` is an alternative with hard-coded SQL. Its entry is **commented out** in both descriptors. It closes resources only on success (`C/dao/CloudscapeCatalogDAO.java:66-151`).

**Model** (all Serializable)
- `Category(id, name, description)`.
- `Product(id, name, description)`.
- `Item` (`C/model/Item.java:47-141`):
  - Fields: `category`, `productId`, `productName`, `attribute1..5`, `itemId`, `description` (defaults to `"none"`), `imageLocation`, and prices `listPrice` and `unitCost` (both `double`).
  - `getListCost()` returns the list price.
  - `getAttribute()` returns `attribute1`.
- `Page(List, start, hasNext)` (`C/model/Page.java:45-94`):
  - Has a shared `EMPTY_PAGE`.
  - `isPreviousPageAvailable()` is `start > 0`.
  - `getStartOfNextPage()` is `start + size`.
  - `getStartOfPreviousPage()` is `max(start - size, 0)`.

**Helper**
- `CatalogHelper` is a Serializable JavaBean that JSPs use with **session scope** (`C/client/CatalogHelper.java`).
  - Defaults: `count = 2`, `start = 0` (82-83).
  - String setters: locale, count, start, categoryId, productId, itemId, searchQuery (97-147).
  - On the EJB path it calls `ServiceLocator` and `create()` on every call (338-348).

**Utilities and exceptions**
- `DatabaseNames` builds `_ja`/`_zh` table-name suffixes. It is dead code.
- `JNDINames` declares `USE_CATALOG_EJB`, which is unused.
- `CatalogDAOSysException` is a `RuntimeException`. `CatalogException` is a checked exception.

## 3. Deployment descriptors
- **`LS/components/catalog/src/ejb-jar.xml`**
  - Stateless session bean with container-managed transactions (48-56).
  - Env-entry `param/CatalogDAOClass = GenericCatalogDAO`. The Cloudscape DAO is commented out (57-62).
  - Env-entry `param/CatalogDAODatabase = cloudscape`. The oracle value is commented out (63-68).
  - Resource refs `jdbc/CatalogDB` and `url/CatalogDAOSQLURL` (69-78).
  - `<unchecked/>` method permissions (84-90).
  - All 7 methods have transaction attribute **Required** (91-181).
- **`P/docroot/WEB-INF/web.xml`** has a block titled "Enable Fast Lane Pattern" (169-199). It declares the same resource refs and env-entries for the web tier.
- **`P/sun-j2ee-ri.xml`**
  - `jdbc/CatalogDB` maps to `jdbc/petstore/PetStoreDB`, with inline demo credentials (49-56, 509-516).
  - **`url/CatalogDAOSQLURL` maps to `http://localhost:8000/petstore/CatalogDAOSQL.xml`** (57-60, 517-520). The application reads its own SQL file over HTTP.
  - `CatalogEJB` is bound at `ejb/petstore/catalog/Catalog` (507-508).
- **Local references to `ejb/Catalog`:**
  - `ShoppingControllerEJB` declares one (`P/ejb-jar.xml:87-93`). No code uses it.
  - The cart declares one (`LS/components/cart/src/ejb-jar.xml:56-62`).

## 4. Tables & SQL

**DDL** (`P/docroot/populate/PopulateSQL.xml`, Cloudscape block 45-172; the Oracle block 173-300 uses `varchar` instead of `char`)

| Table | Columns | Keys | Lines |
|---|---|---|---|
| `category` | `catid char(10)` | PK | 51-52 |
| `category_details` | `catid`, `name varchar(80)`, `image varchar(255)`, `descn varchar(255)`, `locale char(10)` | PK (catid, locale); FK → category | 66-71 |
| `product` | `productid char(10)`, `catid` | PK productid; FK → category | 85-90 |
| `product_details` | `productid`, `locale`, `name`, `image`, `descn` | PK (productid, locale); FK → product | 104-112 |
| `item` | `itemid char(10)`, `productid` | PK itemid; FK → product | 126-132 |
| `item_details` | `itemid`, `listprice decimal(10,2)`, `unitcost decimal(10,2)`, `locale`, `image char(255)`, `descn`, `attr1..attr5 varchar(80)` | PK (itemid, locale); FK → item | 146-161 |

**Runtime SQL** (`P/docroot/CatalogDAOSQL.xml`, Cloudscape block 63-128; Oracle block 129-194 is unused)

| Statement | SQL (summary) | Lines |
|---|---|---|
| GET_CATEGORY | `category ⋈ category_details where locale=? and catid=?` | 64-70 |
| GET_CATEGORIES | `... where locale=? order by name` | 71-77 |
| GET_PRODUCT | `product ⋈ product_details where locale=? and productid=?` | 78-84 |
| GET_PRODUCTS | `... where locale=? and catid=? order by name` | 85-91 |
| GET_ITEM | `item ⋈ item_details ⋈ product_details ⋈ product where b.locale=? and itemid=?` | 92-101 |
| GET_ITEMS | the same joins, `where b.locale=? and productid=?` | 102-111 |
| SEARCH_ITEMS | `where b.locale=? and ((lower(name) like ? or lower(catid) like ? or lower(b.descn) like ?)`, then one `or (...)` group per extra keyword (`occurrence=VARIABLE`), then `)` | 112-127 |

**Search**
- The query is split on whitespace into a `HashSet` of keywords. An empty query returns `EMPTY_PAGE`.
- Each keyword is bound three times as `"%"+kw+"%"`.
- In `GenericCatalogDAO` the keywords are **not lower-cased**, but the SQL compares against `lower(...)` (`GenericCatalogDAO.java:343-366`). `CloudscapeCatalogDAO`, which is unused, does lower-case them.
- `%` and `_` are not escaped.
- The locale is bound as `Locale.toString()`, for example `en_US`.

**Paging**
- The DAO calls `rs.absolute(start+1)`, then reads rows while `(hasNext = rs.next()) && --count > 0`.
- It returns `new Page(list, start, hasNext)`.
- `getCategory`, `getProduct` and `getItem` return **null** when no row matches (Generic 174, 227, 294).

**Mapping quirk**
- `getItems` calls `new Item(productID, catid, name, itemid, …)`. The `Item` constructor order is `(category, productId, productName, itemId, …)`.
- As a result, items from `getItems` have **`category` and `productId` swapped** (`GenericCatalogDAO.java:319-323`; `Item.java:63-66`).

**Seed data** (`P/docroot/populate/Populate-UTF8.xml`, the `<Catalog>` section at 204-1198)
- **5 categories:** FISH, DOGS, REPTILES, CATS, BIRDS (206-264). None of them has a Description element.
- **16 products** (278-533):

| ID | Category | Name |
|---|---|---|
| FI-SW-01 | FISH | Angelfish |
| FI-SW-02 | FISH | Tiger Shark |
| FI-FW-01 | FISH | Koi |
| FI-FW-02 | FISH | Goldfish |
| K9-BD-01 | DOGS | Bulldog |
| K9-PO-02 | DOGS | Poodle |
| K9-DL-01 | DOGS | Dalmation |
| K9-RT-01 | DOGS | Golden Retriever |
| K9-RT-02 | DOGS | Labrador Retriever |
| K9-CW-01 | DOGS | Chihuahua |
| RP-SN-01 | REPTILES | Rattlesnake |
| RP-LI-02 | REPTILES | Iguana |
| FL-DSH-01 | CATS | Manx |
| FL-DLH-02 | CATS | Persian |
| AV-CB-01 | BIRDS | Amazon Parrot |
| AV-SB-02 | BIRDS | Finch |

- **28 items**, EST-1 to EST-28 (552-1174).
- **Locales:** en-US, ja-JP and zh-CN. The loader stores them as `en_US`, `ja_JP` and `zh_CN` (`P/com/.../tools/populate/XMLDBHandler.java:178-181`).
- **Prices are per locale and per currency.** For example, EST-1 has list price 16.50 and unit cost 10.00 in en-US, 1951/1551 in ja-JP, and 142/86 in zh-CN (552-571).
- **ItemDetails coverage:** 28 in en-US, **27 in ja-JP** (EST-15 has no ja-JP details, line 882), and 28 in zh-CN.

## 5. Messaging
None. The only XML is `CatalogDAOSQL.xml`, which the DAO fetches over HTTP.

## 6. Screens & request mappings
There are no `*.do` mappings. The pages are `*.screen` URLs served by `TemplateServlet`. All screens below include `sidebar.jsp` and `mylist.jsp` (`P/docroot/WEB-INF/screendefinitions_en_US.xml`).

| Screen | Body | Title | Lines |
|---|---|---|---|
| main | `/main.jsp` | Welcome to the BluePrints Petstore | 45-53 |
| category | `/category.jsp` | Items | 65-72 |
| product | `/product.jsp` | Product | 74-81 |
| item | `/item.jsp` | Item | 83-90 |
| search | `/search.jsp` | Search | 101-108 |

JSPs (all use `jsp:useBean CatalogHelper scope="session"`):
- **`category.jsp`**
  - Request parameters: `category_id`, `start`, `count`. Defaults are start 0 and count 2.
  - The locale is fixed to `en_US`.
  - Links go to `product.screen?product_id=`, plus previous/next links.
  - Wrapped in `waf:cache name="page" scope="context" duration=300000` (47-142).
- **`product.jsp`**
  - Request parameter: `product_id`.
  - Shows attribute, product name and list price, with links to `item.screen`.
  - Wrapped in `waf:cache "product_en_US"`.
- **`item.jsp`**
  - Request parameter: `item_id`.
  - Shows the image, List Price (`listCost`) and Your Price (`unitCost`).
  - Has an "Add to Cart" link to `cart.do?action=purchase&itemId=` (65-77).
- **`search.jsp`**
  - Request parameter: `keywords`.
  - Shows a message when there are no results, and previous/next links.
  - Rows show **`unitCost`** (116). The cart and product pages show the list price.
- **`sidebar.jsp`** lists categories (start 0, count 5) and is wrapped in `waf:cache "sidebar_en_US"`.
- **`mylist.jsp`** lists products in the profile's favourite category (count 10).
- **`main.jsp`** is an image map linking to `category.screen?category_id=` for each of the five categories.
- **`banner.jsp`** has the search form (field `keywords`, posts to `search.screen`) and links to `changelocale.do?locale=…`.

Localized copies under `ja/` and `zh/` set the bean locale to `ja_JP` or `zh_CN`.

The cache key is `requestURL#name?queryString` (`LS/waf/src/view/taglibs/com/sun/j2ee/blueprints/taglibs/smart/CacheTag.java:71-73`). Cached pages are therefore kept separately for each query string. See [waf.md](waf.md).

## 7. Dependencies
- **Depends on:** servicelocator (the EJB path and `CloudscapeCatalogDAO`) and util/tracer.
- **Used by:**
  - cart, through the EJB path
  - petstore JSPs, through the fast lane
  - `PopulateServlet`, which uses `CATALOG_DATASOURCE`

## 8. Unconfirmed / open questions
1. Does any screen display the swapped `category`/`productId` fields from `getItems`? `product.jsp` uses neither field.
2. Search is case-sensitive for upper-case keywords, by reading the code (open question for parity). This has not been run.
3. What does a ja_JP request for EST-15 render? `getItem` returns null in that case.
4. `CHAR(10)` padding semantics when comparing against unpadded bound values depend on the database.
5. `category_details.descn` is never seeded, so `Category.description` is null.
