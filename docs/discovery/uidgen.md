# Discovery: uidgen

> Facts only, from static reading of the legacy source. `LS` = `legacy/petstore1.3.1_02/src`.
> Line references were spot-checked against the source.

## 1. Responsibility
- The component hands out unique string IDs for a prefix that the caller supplies. Each prefix has one persistent CMP counter.
  The interface states that the prefix must not be null (`LS/components/uidgen/src/com/sun/j2ee/blueprints/uidgen/ejb/UniqueIdGeneratorLocal.java:42-43`).
- Petstore uses it in one place only: to create the order ID when an order is placed
  (`LS/apps/petstore/src/com/sun/j2ee/blueprints/petstore/controller/ejb/actions/OrderEJBAction.java:98-110,115`).

## 2. Classes
Package root: `LS/components/uidgen/src/com/sun/j2ee/blueprints/uidgen/`.

### UniqueIdGeneratorEJB
A stateless session bean with container-managed transactions and local interfaces only (`LS/components/uidgen/src/ejb-jar.xml:71-78`).
- `UniqueIdGeneratorLocalHome.create()` (`ejb/UniqueIdGeneratorLocalHome.java:43-45`).
- `UniqueIdGeneratorLocal.getUniqueId(String idPrfix)` (`ejb/UniqueIdGeneratorLocal.java:40-43`). The parameter name is misspelled `idPrfix` in the source.
- `ejbCreate()` looks up `java:comp/env/ejb/Counter`. A `NamingException` is wrapped in an `EJBException` (`ejb/UniqueIdGeneratorEJB.java:56-63`).
- `getUniqueId(prefix)` returns `getCounter(prefix).getNextValue()` (`UniqueIdGeneratorEJB.java:67-69`).
- `getCounter(name)` (`UniqueIdGeneratorEJB.java:74-86`):
  - It calls `findByPrimaryKey(name)`.
  - If that throws `FinderException`, it calls `create(name)`.
  - If `create` throws `CreateException`, it throws `EJBException("Could not create counter …")`.

### CounterEJB
A CMP 2.x entity bean (`LS/components/uidgen/src/ejb-jar.xml:46-56`).
- The primary key is `java.lang.String`, held in field `name` (`ejb-jar.xml:53,65`). The abstract schema is `Counter`. The bean is not reentrant (`ejb-jar.xml:54-56`).
- CMP fields are `counter` (int) and `name` (String) (`ejb-jar.xml:57-64`; `counter/ejb/CounterEJB.java:50-54`).
- The local home has `create(String)` and `findByPrimaryKey(String)` (`counter/ejb/CounterLocalHome.java:43-48`). The local interface has `getNextValue()` (`counter/ejb/CounterLocal.java:41-44`). There is no EJB-QL.
- `ejbCreate(name)` sets `name` and sets `counter = 0` (`CounterEJB.java:58-62`).

### Algorithm
- `getNextValue()` (`CounterEJB.java:67-71`):
  - It computes `count = getCounter() + 1` and calls `setCounter(count)`.
  - It returns `getName() + String.valueOf(count)`.
- There is one row per prefix. The increment is +1 per call. There is no block allocation and no caching: every call reads and writes the row through CMP.
- The first ID for a new prefix is `prefix + "1"`. The number has no padding and is not fixed-width.
- **Petstore calls `getUniqueId("1001")`** (`OrderEJBAction.java:110`). Order IDs are therefore `10011`, `10012`, … `10019`, `100110`, `100111`, …
- The ID is set on the purchase order (`OrderEJBAction.java:115`) and returned in `OrderEventResponse` (`OrderEJBAction.java:168`).
- The completion page shows it as "Your order Id is `<c:out value="${orderresponse.orderId}"/>`" (`LS/apps/petstore/src/docroot/order_completed.jsp:49`).

## 3. Deployment descriptors

### Component `ejb-jar.xml` (`LS/components/uidgen/src/ejb-jar.xml`)
- UniqueIdGeneratorEJB has an `ejb-local-ref ejb/Counter` that links to `CounterEJB` (79-85).
- Both beans use `use-caller-identity` (66-69, 86-89).
- Every listed method is `<unchecked/>`, and the file declares no security roles (93-202).
- Transaction attributes:

| Bean / interface / method | Attribute | Lines |
|---|---|---|
| CounterEJB Local `remove()` | Required | 203-211 |
| CounterEJB LocalHome `create(String)` | Required | 212-222 |
| CounterEJB Local `getNextValue()` | Required | 223-231 |
| UniqueIdGeneratorEJB Local `getUniqueId(String)` | Required | 232-242 |
| CounterEJB `findByPrimaryKey`; UniqueIdGeneratorEJB home `create()` | not declared | — |

### Petstore descriptors and code
- `ShoppingControllerEJB` declares `ejb-local-ref ejb/UniqueIdGenerator`, which links to `UniqueIdGeneratorEJB` (`LS/apps/petstore/src/ejb-jar.xml:110-118`).
- Its `processEvent(Event)` method is Required (`ejb-jar.xml:237-245`).
- `JNDINames.UIDG_EJBHOME = "java:comp/env/ejb/UniqueIdGenerator"` (`LS/apps/petstore/src/com/sun/j2ee/blueprints/petstore/util/JNDINames.java:57-58`).
- `application.xml` includes the module `uidgen-ejb.jar` (`LS/apps/petstore/src/application.xml:62`).

### `sun-j2ee-ri.xml` (`LS/apps/petstore/src/sun-j2ee-ri.xml`)
- JNDI names:
  - CounterEJB is `ejb/petstore/uidgen/Counter` (583-584).
  - UniqueIdGeneratorEJB is `ejb/petstore/uidgen/UniqueIdGenerator` (636-637).
- IOR security on both beans: `username_password`, realm `default`, required `true` (585-600, 638-653).
- The CMP datasource is `jdbc/petstore/PetStoreDB`. It is configured with a default resource principal holding inline demo credentials (660-666). The values are not reproduced here; see audit.md.
- The webservices variant is identical (`LS/webservices/apps/petstore/src/sun-j2ee-ri.xml:580-637`).

## 4. Tables & SQL
The J2EE RI generates all SQL into `LS/apps/petstore/src/sun-j2ee-ri.xml`. All of it is parameterized.

**DDL** (628-629):
```sql
CREATE TABLE "CounterEJBTable" ("counter" INTEGER NOT NULL , "name" VARCHAR(255),
  CONSTRAINT "pk_CounterEJBTabl" PRIMARY KEY ("name") )
```

| Operation | SQL | Line |
|---|---|---|
| storeRow | `UPDATE "CounterEJBTable" SET "counter" = ? WHERE "name" = ?` | 605 |
| loadRow | `SELECT "counter" FROM "CounterEJBTable" WHERE "name" = ?` | 609 |
| deleteRow | `DELETE FROM "CounterEJBTable" WHERE "name" = ?` | 613 |
| createRow | `INSERT INTO "CounterEJBTable" ( "counter" , "name" ) VALUES ( ? , ? )` | 617 |
| deleteTable | `DROP TABLE "CounterEJBTable"` | 621 |
| findByPrimaryKey | `SELECT "name" FROM "CounterEJBTable" WHERE "name" = ?` | 625 |

- The table is created on deploy and dropped on undeploy (`create-table-deploy` and `delete-table-undeploy` are both true, 631-632).
- There are no seed rows. The `"1001"` row is created lazily on the first order (`UniqueIdGeneratorEJB.java:77-81`).

## 5. Messaging
None in the component. The generated ID ends up in the PurchaseOrder XML that is sent through asyncsender (`OrderEJBAction.java:115,147-153`). See [asyncsender.md](asyncsender.md).

## 6. Screens & request mappings (where used)
1. `order.do` runs `OrderHTMLAction`, which leads to screen `order_complete.screen` (`LS/apps/petstore/src/docroot/WEB-INF/mappings.xml:78-80`).
2. `OrderEvent` is handled by `OrderEJBAction` (`mappings.xml:43-46`; `ejb-jar.xml:72-76`).
3. The response is stored in the request attribute `orderresponse` (`OrderHTMLAction.java:162`; `PetstoreKeys.java:55`).
4. Screen `order_complete` renders `/order_completed.jsp` (`LS/apps/petstore/src/docroot/WEB-INF/screendefinitions_en_US.xml:119-123`).
   Localized copies: `docroot/ja/order_completed.jsp:51`, and `screendefinitions_zh_CN.xml:128-132`.

## 7. Dependencies
- **Depends on:** the J2EE API only (`LS/components/uidgen/src/build.xml:69,72`).
- **Used by:** petstore `OrderEJBAction`, through `ShoppingControllerEJB`'s local ref. Nothing else in `LS/components` references uidgen.

## 8. Unconfirmed / open questions
1. **IDs consumed by empty-cart orders.** The ID is allocated before the empty-cart check (`OrderEJBAction.java:110` vs `130-132`). `ShoppingCartEmptyOrderException` is a checked exception, so under EJB 2.x the counter increment probably commits and that ID is skipped. Whether anything calls `setRollbackOnly` has not been confirmed.
2. **Undeclared transaction attributes.** The J2EE 1.3 RI's default for methods without an attribute is not confirmed.
3. **Concurrent first use.** Two first calls for a new prefix at the same time could both create the row. The second would hit a duplicate key, giving `CreateException` and then `EJBException`. Isolation and locking of concurrent increments depend on the RI and the database. The descriptors do not specify them.
4. **Overflow.** Overflow past `Integer.MAX_VALUE` is not handled (`CounterEJB.java:68`).
5. **uidgen lookup failure.** If the lookup or `create()` fails, the exception is only printed and `uidgen` stays null. Line 110 would then throw a NullPointerException (`OrderEJBAction.java:99-110`). This is inferred from the code and has not been run.
6. **Client jar contents.** The component's `ejbclientjar` target deletes paths that do not belong to uidgen, such as `uidgen/account/ejb/AccountEJB.class` (`LS/components/uidgen/src/build.xml:105-110`). These look like copy-paste leftovers, and the jar's real contents have not been verified.
7. **OPC's use of the ID.** Whether OPC relies on this ID format has not been traced. `PurchaseOrderEJB.java:261` (OPC side) sets the orderId from `getPoId()`.
