# Discovery: purchaseorder (with lineitem)

> Facts only, from static reading of the legacy source. `LS` = `legacy/petstore1.3.1_02/src`.
> Line references were spot-checked against the source, including the credit-card argument order and the PO DOM construction.

## 1. Responsibility
- **On the petstore side**, the code uses only the non-EJB value classes `PurchaseOrder` and `LineItem`. It also uses the value classes `ContactInfo`, `Address` and `CreditCard`, which are bundled in.
  - `OrderEJBAction` builds the order from these classes, serializes it to XML, and sends it over JMS through asyncsender (`LS/apps/petstore/src/com/sun/j2ee/blueprints/petstore/controller/ejb/actions/OrderEJBAction.java:90-153`).
- **On the OPC side** (out of scope), the component contains the CMP entities `PurchaseOrderEJB`, `LineItemEJB`, `ContactInfoEJB`, `AddressEJB` and `CreditCardEJB`, plus `PurchaseOrderHelper`.
  - OPC deploys them and persists the received order (`LS/apps/opc/src/com/sun/j2ee/blueprints/opc/ejb/PurchaseOrderMDB.java:151-154`).
- **Petstore does not deploy the PO EJBs.**
  - `LS/apps/petstore/src/application.xml:47-65` has no `po-ejb.jar`.
  - `LS/apps/opc/src/application.xml:51` does have `po-ejb.jar`.
  - Petstore only bundles `po-ejb-client.jar` (`LS/apps/petstore/src/build.xml:148-149,155,218,269`).

## 2. Classes

### `PurchaseOrder` value object
File: `LS/components/purchaseorder/src/com/sun/j2ee/blueprints/purchaseorder/ejb/PurchaseOrder.java`

| Field | Type | Line |
|---|---|---|
| locale | `Locale`, default `Locale.US` | 74 |
| orderId, userId, emailId | String | 75-77 |
| orderDate | `java.util.Date` | 78 |
| shippingInfo, billingInfo | `ContactInfo` | 79-80 |
| totalPrice | **`float`** | 81 |
| creditCard | `CreditCard` | 82 |
| lineItems | raw `ArrayList`, created lazily | 83, 184-190 |

- `dateFormat` is `new SimpleDateFormat("yyyy-MM-dd")`. No timezone is set on it (73).
- `DTD_PUBLIC_ID` is `-//Sun Microsystems, Inc. - J2EE Blueprints Group//DTD PurchaseOrder 1.1//EN`. `DTD_SYSTEM_ID` is `/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd` (60-61).
- `toXML()` calls `toXML((URL)null)`, which calls `XMLDocumentUtils.toXML(toDOM(), PUBLIC_ID, SYSTEM_ID, "UTF-8", …)` (199-222).
- `toDOM` is at lines 256-276. It has no null checks.
- `fromXML` / `fromDOM` (225-247, 278-320) are used by OPC. If the date cannot be parsed, they fall back to `new Date()` (297-303).
- There is a `main()` test harness (322-358).

### Other value objects
- **`LineItem`** (`LS/components/lineitem/src/com/sun/j2ee/blueprints/lineitem/ejb/LineItem.java`)
  - Fields: `categoryId`, `productId`, `itemId`, `lineNumber` (**String**), `quantity` (int), `unitPrice` (**float**) (63-68).
  - DTD: LineItem 1.1 (54).
  - `toDOM` is at lines 137-146.
- **`ContactInfo`** (`LS/components/contactinfo/src/com/sun/j2ee/blueprints/contactinfo/ejb/ContactInfo.java:63-73,133-141`)
  - Fields: `familyName`, `givenName`, `address`, `email`, `phone`.
- **`Address`** (`LS/components/address/src/com/sun/j2ee/blueprints/address/ejb/Address.java:62-74,144-155`)
  - Fields: `streetName1`, `streetName2`, `city`, `state`, `zipCode`, `country`.
  - The second `StreetName` element is written only when `streetName2` is non-empty.
- **`CreditCard`** (`LS/components/creditcard/src/com/sun/j2ee/blueprints/creditcard/ejb/CreditCard.java`)
  - Constructor: `(cardNumber, expiryDate, cardType)` (68-73).
  - `toDOM` writes elements in the order CardNumber, CardType, ExpiryDate (108-112).

### EJBs (OPC-deployed, listed here for reference only)
- **`PurchaseOrderEJB`** is a CMP 2.x entity bean (`.../purchaseorder/ejb/PurchaseOrderEJB.java`).
  - Fields: `poId` (PK), `poUserId`, `poEmailId`, `poDate` (**long**, epoch millis), `poLocale`, `poValue` (**float**).
  - CMR relationships to `contactInfo`, `creditCard` and `lineItems`.
  - `ejbPostCreate` persists only the shipping info (218).
  - `getData()` sets shippingInfo equal to billingInfo, with the comment `// XXX` (268).
- **`LineItemEJB`** adds a `quantityShipped` field (`LS/components/lineitem/src/com/sun/j2ee/blueprints/lineitem/ejb/LineItemEJB.java:58-136`).
- **Client jar quirk:** the client-jar target deletes `CardEJB.class`, but the real class is `CreditCardEJB`. As a result `CreditCardEJB.class` stays in the client jar (`LS/components/purchaseorder/src/build.xml:132-136`).

## 3. Deployment descriptors relevant to petstore
- `LS/components/purchaseorder/src/ejb-jar.xml` is OPC-only. It defines:
  - EJB-QL `findPOBetweenDates` (126)
  - CMR relationships with cascade-delete (286-397)
- Petstore's own descriptors contain no PurchaseOrder or LineItem references.
- The petstore message path is wired as follows:
  - `LS/apps/petstore/src/ejb-jar.xml:122-126` declares the `ejb/AsyncSender` reference.
  - `LS/apps/petstore/src/sun-j2ee-ri.xml:489-498` maps it to `jms/opc/OrderQueue`.

## 4. Tables & SQL
- **Petstore:** none. The order is not persisted by petstore at all; it is only serialized and sent.
- **Order ID:** comes from uidgen with prefix `"1001"`, giving `10011`, `10012`, … See [uidgen.md](uidgen.md).
- **OPC tables** (out of scope, for reference), all in `LS/apps/opc/src/sun-j2ee-ri.xml`:
  - `PurchaseOrderEJBTable` (645). `poDate` is LONGINT and `poValue` is REAL.
  - `LineItemEJBTable` (694). `unitPrice` is REAL.
  - The join table at 739-743.
  - `ContactInfoEJBTable`, `AddressEJBTable` and `CreditCardEJBTable` (559, 596, 731).

## 5. Messaging: order XML format

### Transport
- The order is sent as a JMS `TextMessage` on `jms/opc/OrderQueue`. See [asyncsender.md](asyncsender.md).
- The consumer is OPC `PurchaseOrderMDB` (`PurchaseOrderMDB.java:114-120,153-154`).

### Serialization
- UTF-8, `INDENT=yes`, through the identity Transformer (`LS/components/xmldocuments/src/com/sun/j2ee/blueprints/xmldocuments/XMLDocumentUtils.java:56,364-386`).
- The DOCTYPE written is:
```
<!DOCTYPE PurchaseOrder PUBLIC "-//Sun Microsystems, Inc. - J2EE Blueprints Group//DTD PurchaseOrder 1.1//EN"
  "/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd">
```
- Value formatting (`XMLDocumentUtils.java:297-311`):
  - A null string is written as an empty element.
  - A `float` is written with `Float.toString`.
  - An `int` is written with `Long.toString`.

### Element tree, in document order
The tree below is taken from `PurchaseOrder.java:256-276`.

```
PurchaseOrder  @locale = Locale.toString(), e.g. "en_US"
├─ OrderId       uidgen value, e.g. "10011"                           OrderEJBAction:110,115
├─ UserId        ShoppingClientFacade.getUserId() (signed-on user)    :112-116
├─ EmailId       billTo email                                        :117
├─ OrderDate     yyyy-MM-dd of new Date(), JVM default timezone       :118; PurchaseOrder:73
├─ ShippingInfo/ContactInfo   ← shipTo (form fields suffixed _b)       :119
│    FamilyName, GivenName,
│    Address(StreetName, StreetName?, City, State, ZipCode, Country),
│    Email, Phone
├─ BillingInfo/ContactInfo    ← billTo (form fields suffixed _a)       :120
├─ TotalPrice    float sum of (float)unitCost × qty                    :123,137-138,146
├─ CreditCard(CardNumber, CardType, ExpiryDate)                       :121
└─ LineItem+     one per cart item, in cart HashMap iteration order    :133-145
     CategoryId, ProductId, ItemId,
     LineNum ("0","1",…), Quantity, UnitPrice (float list price)
```

### Credit card values in the emitted XML
`OrderHTMLAction` hard-codes `new CreditCard("1234-2334", "Duke Express", "10/2001")` (`LS/apps/petstore/src/com/sun/j2ee/blueprints/petstore/controller/web/actions/OrderHTMLAction.java:82`). The constructor signature is `(cardNumber, expiryDate, cardType)`, so the second and third arguments land in the wrong fields. The XML petstore emits is therefore:

| Element | Value |
|---|---|
| `CardNumber` | `1234-2334` |
| `CardType` | `10/2001` |
| `ExpiryDate` | `Duke Express` |

The checkout form has no credit-card fields (see §6).

### Governing DTDs
- `LS/components/purchaseorder/src/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd:38-68` includes ContactInfo 1.1, LineItem 1.1 and CreditCard 1.1.
- The individual DTDs are listed in [xmldocuments.md](xmldocuments.md).
- The older 1.0 DTD at `LS/components/xmldocuments/src/rsrc/schemas/PurchaseOrder.dtd` is **not** used by this path.

## 6. Screens & request mappings (checkout)
All files below are under `LS/apps/petstore/src/docroot/`.

1. **Check Out link.** `cart.jsp:106` links "Check Out" to `enter_order_information.screen`. That screen is protected by sign-on (`WEB-INF/signon-config.xml:65-70`).
2. **Order form screen.** `enter_order_information` is defined in `WEB-INF/screendefinitions_en_US.xml:137-143` and renders `/enter_order_information.jsp`. ja and zh variants exist.
3. **The form itself.** It is `<waf:form name="order_ino" method="POST" action="order.do">` (`enter_order_information.jsp:50`).
   - **Billing Information**, fields suffixed `_a` (lines 48-185):
     - `given_name`, `family_name`
     - `address_1`, `address_2`
     - `city`
     - `state_or_province`: a select with California / New York / Texas
     - `postal_code`
     - `country`: a select with United States / Canada / Japan / China
     - `telephone_number`, `email`
   - **Shipping Information**, fields suffixed `_b` (lines 191-326). Its country list omits China (292-297).
   - Field defaults come from `customer.account.contactInfo`.
   - There are **no credit-card fields**.
4. **Form submission.** `order.do` is handled by `OrderHTMLAction` and goes to `order_complete.screen` (`WEB-INF/mappings.xml:78-80`).
   - `OrderEvent` is handled by `OrderEJBAction` (`mappings.xml:43-46`).
   - Required fields are last name, first name, street, city, state, postal code and telephone. Email and country are not required.
   - If a required field is missing, `OrderHTMLAction` sets `MissingFormDataException` on the request and returns null (`OrderHTMLAction.java:88-158`).
5. **Success.** The `order_complete` screen (`screendefinitions_en_US.xml:119-126`) renders `order_completed.jsp`. It shows "Your Order is Complete", the order id and the email (`order_completed.jsp:45-55`). The response object is held in request attribute `orderresponse` (`OrderHTMLAction.java:161-163`).
6. **Empty cart.** `ShoppingCartEmptyOrderException` maps to `cart_empty_order_error.screen` (`mappings.xml:108`).
7. **Afterwards.** The cart is emptied, even when the send failed (`OrderEJBAction.java:155-167`).

## 7. Dependencies
- **purchaseorder depends on:**
  - xmldocuments
  - contactinfo, address, creditcard and lineitem, whose classes are copied into its jars (`LS/components/purchaseorder/src/build.xml:77-81,95-100`)
  - servicelocator
- **Who depends on purchaseorder:**
  - petstore, through the client jar
  - OPC, through the EJB jar
  - the webservices variants
- **What the petstore order path also needs:** uidgen, asyncsender, cart (`CartItem`), and WAF (`EJBActionSupport`).

## 8. Unconfirmed / open questions
1. **Exact whitespace and XML declaration of the output.** These depend on the JAXP Transformer shipped with the J2EE RI.
2. **OrderDate timezone.** The date depends on the server's default timezone.
3. **Missing form data.** When required fields are missing, does WAF still dispatch the event? If it does, `billTo.getEmail()` would throw an NPE (`OrderEJBAction.java:117`). See [waf.md](waf.md).
4. **OPC validation setting.** The value of the OPC env-entry for PurchaseOrder validation was not checked.
5. **Hard-coded credit card.** Whether the migration keeps the hard-coded, field-swapped card is a decision for the owner. It is listed in audit.md.
6. **Float formatting.** `Float.toString` switches to exponent form at 1e7 and above.
