# Discovery: asyncsender

> Facts only, from static reading of the legacy source. `LS` = `legacy/petstore1.3.1_02/src`.
> Line references were spot-checked against the source.

## 1. Responsibility
- The `AsyncSenderEJB` component is a stateless session EJB with a local interface and one business method, `sendAMessage(String)`. The method wraps the string in a JMS `TextMessage` and sends it to the queue bound at `java:comp/env/jms/AsyncSenderQueue`.
  Evidence: `LS/components/asyncsender/src/com/sun/j2ee/blueprints/asyncsender/ejb/AsyncSender.java:44-47`, `.../ejb/AsyncSenderEJB.java:68-90`, `LS/components/asyncsender/src/ejb-jar.xml:46-52`.
- The component does not fix the physical destination. Each application's `sun-j2ee-ri.xml` binds it:
  - In petstore, it sends to `jms/opc/OrderQueue` (`LS/apps/petstore/src/sun-j2ee-ri.xml:496-499`).
  - In admin (out of scope), it sends to `jms/opc/OrderApprovalQueue` (`LS/apps/admin/src/sun-j2ee-ri.xml:95-98`).

## 2. Classes
Package root: `LS/components/asyncsender/src/com/sun/j2ee/blueprints/asyncsender/`.

| Class | Lines | Facts |
|---|---|---|
| `ejb/AsyncSender` | 44-47 | Local interface (`EJBLocalObject`). Declares `void sendAMessage(String message)` with no checked exceptions. |
| `ejb/AsyncSenderLocalHome` | 45-47 | `EJBLocalHome`. Declares `AsyncSender create() throws CreateException`. |
| `ejb/AsyncSenderEJB` | 49-100 | Bean class (`SessionBean`). Fields: `SessionContext sc`, `Queue q`, `QueueConnectionFactory qFactory` (51-53). |
| `util/JNDINames` | 46-65 | `ASYNCSENDER_LOCAL_EJB_HOME = "java:comp/env/ejb/AsyncSender"` (51-52), `QUEUE_CONNECTION_FACTORY = "java:comp/env/jms/QueueConnectionFactory"` (56-57), `ASYNC_SENDER_QUEUE = "java:comp/env/jms/AsyncSenderQueue"` (59-60). |

**`ejbCreate`** (`AsyncSenderEJB.java:58-66`):
- Creates a `ServiceLocator` and looks up the connection factory and the queue. It caches both in instance fields.
- On `ServiceLocatorException` it throws `EJBException("AsyncSenderEJB.ejbCreate failed", sle)`.

**`sendAMessage`** (`AsyncSenderEJB.java:68-90`):
- Opens a new connection on every call (74).
- Creates the session with `createQueueSession(true, 0)`: transacted, acknowledge mode 0 (75). The class never calls `commit()` or `rollback()`, and never calls `qConnect.start()`.
- Creates a `TextMessage`, sets its text to the argument, and calls `qSender.send(jmsMsg)` with one argument (76-79). The code sets no delivery mode, priority, TTL, correlation ID, JMSType or message properties.
- If anything fails, it catches `Exception`, calls `e.printStackTrace()`, and rethrows as `EJBException("askMDBToSendAMessage: Error!", e)` (80-82).
- The `finally` block closes the connection if it is non-null, inside an empty catch. The session and sender are not closed explicitly (83-89).

**Lifecycle methods:**
- `setSessionContext` is empty, so the `sc` field is never assigned (92).
- `ejbRemove`, `ejbActivate` and `ejbPassivate` are empty (94-99).

## 3. Deployment descriptors

**Component `ejb-jar.xml`** (`LS/components/asyncsender/src/ejb-jar.xml`):
- EJB 2.0 DTD (41).
- `AsyncSenderEJB` is a Stateless session bean with container-managed transactions (48-53).
- `security-identity` is `use-caller-identity` (54-57).
- `resource-ref jms/QueueConnectionFactory` (`javax.jms.QueueConnectionFactory`, Container auth, Shareable) (58-63).
- `resource-env-ref jms/AsyncSenderQueue` (`javax.jms.Queue`) (64-67).
- `method-permission` is `<unchecked/>` for every local and local-home method (71-121).
- `container-transaction`: `sendAMessage(java.lang.String)` is **Required** (122-132).

**Packaging:**
- `LS/components/asyncsender/src/build.xml:91-101` builds `asyncsender-ejb.jar`.
- `build.xml:103-112` builds a client jar that leaves out `AsyncSenderEJB.class` (108).

**Petstore application:**
- The EAR includes `asyncsender-ejb.jar` (`LS/apps/petstore/src/application.xml:52-54`).
- `ShoppingControllerEJB` (stateful, CMT) declares `ejb-local-ref ejb/AsyncSender`, which links to `AsyncSenderEJB` (`LS/apps/petstore/src/ejb-jar.xml:120-128`). Its `processEvent(Event)` method is Required (`ejb-jar.xml:233-243`).
- The `sun-j2ee-ri.xml` module entry (`LS/apps/petstore/src/sun-j2ee-ri.xml:466-502`):
  - JNDI name `ejb/petstore/asyncsender/AsyncSender` (470-471).
  - IOR security: auth-method `none`, caller propagation `none` (472-487).
  - The connection factory maps to `jms/petstore/QueueConnectionFactory`. A default resource principal with inline demo credentials is configured there (488-495). The values are not reproduced here; see audit.md.
  - The queue maps to **`jms/opc/OrderQueue`** (496-499).
- The webservices variant uses the same bindings (`LS/webservices/apps/petstore/src/sun-j2ee-ri.xml:467-498`).

**Server setup:**
- `legacy/petstore1.3.1_02/setup.xml:107` runs `-addJmsDestination jms/opc/OrderQueue queue`.
- `legacy/petstore1.3.1_02/setup.xml:156` runs `-addJmsFactory jms/petstore/QueueConnectionFactory queue`.

## 4. Tables & SQL
None. There is no SQL, DAO or datasource reference anywhere under `LS/components/asyncsender/src/`.

## 5. Messaging

| Aspect | Fact | Evidence |
|---|---|---|
| Logical destination | `java:comp/env/jms/AsyncSenderQueue` (`javax.jms.Queue`) | `JNDINames.java:59-60`; `ejb-jar.xml:64-67` |
| Physical destination (petstore) | `jms/opc/OrderQueue` | `LS/apps/petstore/src/sun-j2ee-ri.xml:498`; `setup.xml:107` |
| Connection factory | `jms/petstore/QueueConnectionFactory` | `LS/apps/petstore/src/sun-j2ee-ri.xml:489-490`; `setup.xml:156` |
| Session | transacted=`true`, ack mode `0`, no commit or rollback in code | `AsyncSenderEJB.java:75` |
| Message type | `javax.jms.TextMessage` | `AsyncSenderEJB.java:77` |
| Payload (petstore) | `PurchaseOrder.toXML()`. DTD public ID `-//Sun Microsystems, Inc. - J2EE Blueprints Group//DTD PurchaseOrder 1.1//EN`, system ID `/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd`. See [purchaseorder.md](purchaseorder.md). | `OrderEJBAction.java:153`; `LS/components/purchaseorder/src/com/sun/j2ee/blueprints/purchaseorder/ejb/PurchaseOrder.java:60-61,199-207` |
| Delivery mode, priority, TTL, properties | None set in code | `AsyncSenderEJB.java:73-79` |
| Consumer (OPC, out of scope) | `com.sun.j2ee.blueprints.opc.ejb.PurchaseOrderMDB` | `LS/apps/opc/src/sun-j2ee-ri.xml:85-86`; `LS/apps/opc/src/ejb-jar.xml:111-119` |

## 6. Screens & request mappings (where triggered)
1. `order.do` runs the web action `OrderHTMLAction`, which leads to the screen `order_complete.screen` (`LS/apps/petstore/src/docroot/WEB-INF/mappings.xml:78-80`).
2. `OrderEvent` is handled by `OrderEJBAction`. This mapping appears in `mappings.xml:43-46` and in `LS/apps/petstore/src/ejb-jar.xml:72-76` (env-entry `param/event/OrderEvent`).
3. `OrderEJBAction.perform` (`LS/apps/petstore/src/com/sun/j2ee/blueprints/petstore/controller/ejb/actions/OrderEJBAction.java`):
   - Builds the `PurchaseOrder` (90-146). If the cart is empty, it throws `ShoppingCartEmptyOrderException` (130-132).
   - Looks up `AsyncSender` and calls `sendAMessage(purchaseOrder.toXML())` (147-153).
   - Catches `ServiceLocatorException` and `XMLDocumentException` and only prints them. The `CreateException` catch block is empty (155-164). `EJBException` is not caught.
   - After the try block, it calls `cart.empty()` and returns `OrderEventResponse(email, orderId)` (166-168).

## 7. Dependencies
- **Depends on:** servicelocator (`AsyncSenderEJB.java:45-46`; `build.xml:114-116`), and the J2EE JMS and EJB APIs.
- **Used by:**
  - petstore `OrderEJBAction`, through `ShoppingControllerEJB`'s local ref.
  - admin `AdminRequestBD.updateOrders` (`LS/apps/admin/src/admin/com/sun/j2ee/blueprints/admin/web/AdminRequestBD.java:115-120`). Admin is out of scope.

## 8. Unconfirmed / open questions
- **Effective transactional behavior.** `sendAMessage` is Required under container-managed transactions, but the code asks for a transacted session and never commits. The source cannot show whether the J2EE RI ignored those arguments and enlisted the send in the JTA transaction. That is container behavior.
- **Effective delivery mode.** The JMS default is PERSISTENT, but RI queue persistence settings are not confirmed from source.
- **User-visible result when `sendAMessage` throws `EJBException`.** `cart.empty()` is skipped and the transaction would be marked rollback-only. How WAF then shows the error has not been traced here; see [waf.md](waf.md).
- **Silent lost orders.** On `ServiceLocatorException`, `XMLDocumentException` or `CreateException`, no message is sent, but the cart is emptied and success is returned (`OrderEJBAction.java:155-168`). Whether this was intended is unknown.
