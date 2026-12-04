# Discovery: xmldocuments

> Facts only, from a static reading of the legacy source. Line references were spot-checked against the source.
> Abbreviations:
> - `LS` = `legacy/petstore1.3.1_02/src`
> - `XD` = `LS/components/xmldocuments/src`
> - `PKG` = `XD/com/sun/j2ee/blueprints/xmldocuments`

## 1. Responsibility
- `xmldocuments` is a shared library jar (`xmldocuments.jar`), not an EJB module. It contains:
  - DOM, SAX and JAXP helpers
  - an entity resolver driven by a catalog file
  - an exception type
  - the Order Approval document classes
  - the TPA (supplier and invoice) document editors
  - legacy 1.0 DTDs and XSDs

  Sources: `XD/build.xml:45,76-101,107`.
- Petstore bundles the jar (`LS/apps/petstore/src/build.xml:104,272`; `LS/apps/petstore/src/ejb-jar-manifest.mf:11`).

## 2. Classes

| Class | Facts |
|---|---|
| `XMLDocumentUtils` (`PKG/XMLDocumentUtils.java:55-679`) | **Constants:** `DEFAULT_ENCODING="UTF-8"` (56) and `SCHEMAS_DIRECTORY_PATH` (57).<br>**DOM helpers** (67-272): `getFirstChild` and `getNextSibling` only look at the first element node.<br>**Builders** (274-362): a null value is written as `""` (299). Numbers are written with `Long.toString` and `Float.toString` (305, 310).<br>**Other methods:** `serialize` (364-386), `toXML` (388-436), the parse methods `deserialize`, `transform` and `fromXML` (438-545), the factories (547-624), `checkDocumentType` (626-634) and `getLocaleFromString` (644-678). |
| `CustomEntityResolver` (`PKG/CustomEntityResolver.java:47-218`) | Loads `/com/sun/j2ee/blueprints/xmldocuments/rsrc/EntityCatalog.properties` (49-79). Resolves an entity in this order: parent resolver, then the public ID mapped through the catalog, then the system ID as a URL, then the system ID as a classpath resource (111-217). **No usage outside the component.** |
| `XMLDocumentException` (`PKG/XMLDocumentException.java:45-104`) | Wraps another exception. `getRootCause()` unwraps it recursively. |
| `XMLDocumentEditor` / `DefaultXDE` (`PKG/XMLDocumentEditor.java:47-101`) | Interface for document editors. The default implementation throws `UnsupportedOperationException`. |
| `XMLDocumentEditorFactory` (`PKG/XMLDocumentEditorFactory.java:45-75`) | Creates editors by reflection from a catalog. **No usage found** (grep over `LS`). |
| `ChangedOrder`, `OrderApproval` (`PKG/ChangedOrder.java`, `PKG/OrderApproval.java:66-190`) | Order Approval 1.0 documents. Used by OPC and admin only. |
| `tpa.TPASupplierOrderXDE`, `tpa.TPAInvoiceXDE`, `tpa.TPALineItemUtils` | Namespaced TPA documents. Dates use the `yyyy-MM-dd` format. Used by OPC and supplier only. |

## 3. Config files
- There is no `ejb-jar.xml` or `web.xml`.
- **Entity catalog A, the one the resolver loads:** `PKG/rsrc/EntityCatalog.properties:1-23`. It maps:
  - 1.0 public IDs to `/schemas/*.dtd` (lines 1-7)
  - TPA DTDs and XSD namespaces (lines 9-15)
  - **1.1 component DTDs** (lines 17-23): PurchaseOrder 1.1 maps to `/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd`, and LineItem, Address, ContactInfo and CreditCard 1.1 map to their own components.
- **Entity catalog B:** `XD/rsrc/schemas/EntityCatalog.properties:1-20`. Same as catalog A but without the XSD lines.

## 4. Tables & SQL
None.

## 5. Messaging: serialization, parsing and schemas

### Serialization
`XMLDocumentUtils.serialize` (`PKG/XMLDocumentUtils.java:364-386`) uses the identity `Transformer` (616-619) and sets these output properties:
- `METHOD=xml`
- `DOCTYPE_SYSTEM` and `DOCTYPE_PUBLIC`, when XSD support is off
- `ENCODING`, default UTF-8
- `INDENT=yes`

### Parsing
SAX path (564-610):
- The parser is namespace-aware and is validating only if the caller asks for it.
- **The error handler only prints `warning` and `error` events to stderr. Only `fatalError` throws** (588-603). DTD validity errors therefore do not reject a document.

DOM path (508-545):
- Uses the same print-only error handler.

`checkDocumentType` (626-634):
- **Returns `true` when there is no DOCTYPE.** The code comment blames the identity transformer for not creating doctype nodes.

### Schemas petstore's order actually uses
These DTDs live in other components and are mapped by the catalog. Paths are relative to `LS/components/`. The full element tree is in [purchaseorder.md](purchaseorder.md).

| DTD | Content model |
|---|---|
| `purchaseorder/src/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd:38-68` | `PurchaseOrder (OrderId, UserId, EmailId, OrderDate, ShippingInfo, BillingInfo, TotalPrice, CreditCard, LineItem+)` with attribute `locale` (default `en_US`) |
| `contactinfo/.../rsrc/schemas/ContactInfo.dtd:38-46` | `ContactInfo (FamilyName, GivenName, Address, Email, Phone)` |
| `address/.../rsrc/schemas/Address.dtd:38-43` | `Address (StreetName, StreetName?, City, State, ZipCode, Country?)` |
| `creditcard/.../rsrc/schemas/CreditCard.dtd:38-41` | `CreditCard (CardNumber, CardType, ExpiryDate)` |
| `lineitem/.../rsrc/schemas/LineItem.dtd:38-50` | `LineItem (CategoryId, ProductId, ItemId, LineNum, Quantity, UnitPrice)` |

### DTDs and XSDs shipped in this component
None of them are on petstore's send path.

| File | Root element and content model | Used by |
|---|---|---|
| `XD/rsrc/schemas/PurchaseOrder.dtd` (Purchase Order **1.0**) | `PurchaseOrder (OrderId, UserId, EmailId, OrderDate, ShipAddress, BillAddress, TotalPrice, CreditCard, LineItem+)` | No Java reference |
| `XD/rsrc/schemas/LineItem.dtd` (1.0) | `LineItem (CategoryId, ProductId, ItemId, LineNum, Quantity, UnitPrice)` | No Java reference |
| `XD/rsrc/schemas/SupplierOrder.dtd` (1.0) | `SupplierOrder (orderid, orderdate, shipaddress, lineitem+)`. Declares lowercase `lineitem` but includes `LineItem`. | No Java reference |
| `XD/rsrc/schemas/Invoice.dtd` (1.0) | `Invoice (OrderId, UserId, OrderDate, ShippingDate, LineItem+)` | No Java reference |
| `XD/rsrc/schemas/OrderApproval.dtd` (1.0) | `OrderApproval (Order+)`, where `Order (OrderId, OrderStatus)` | OPC and admin |
| `XD/rsrc/schemas/Mail.dtd` | `Mail (Address, Subject, Content)`. The catalog maps the public ID to the mailer component's copy, not this one. | mailer |
| `PKG/rsrc/schemas/TPA*.dtd`, `TPA*.xsd` | TPA SupplierOrder, Invoice and LineItem documents | OPC and supplier |

### Petstore serialization trace
1. `OrderEJBAction.java:153` calls `purchaseOrder.toXML()` (`LS/apps/petstore/src/com/sun/j2ee/blueprints/petstore/controller/ejb/actions/OrderEJBAction.java`).
2. `PurchaseOrder.toXML()` calls `toXML((URL) null)` (`LS/components/purchaseorder/src/com/sun/j2ee/blueprints/purchaseorder/ejb/PurchaseOrder.java:199-222`).
3. That calls `XMLDocumentUtils.toXML(toDOM(), DTD_PUBLIC_ID, DTD_SYSTEM_ID, "UTF-8", result)`, which goes through `serialize` with XSD support off (`PKG/XMLDocumentUtils.java:388-392`).
4. The result carries the DOCTYPE public ID `-//Sun Microsystems, Inc. - J2EE Blueprints Group//DTD PurchaseOrder 1.1//EN` and the system ID `/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd` (`PurchaseOrder.java:60-61`).
5. **No parsing, validation or entity resolution happens on the petstore side.**
6. OPC parses the message with `PurchaseOrder.fromXML(xml, entityCatalogURL, validate)` (`LS/apps/opc/src/com/sun/j2ee/blueprints/opc/ejb/PurchaseOrderMDB.java:153`).

## 6. Screens & request mappings
None.

## 7. Dependencies
- **Depends on:**
  - JAXP, DOM and SAX only (`PKG/XMLDocumentUtils.java:45-52`)
  - `j2ee.jar` (`XD/build.xml:70-73`)
- **What petstore uses:**
  - Directly: `XMLDocumentException` only. `OrderEJBAction.java:59` imports it, and lines 158-161 catch it and only print it.
  - Transitively: `XMLDocumentUtils`, through `PurchaseOrder`, `ContactInfo`, `Address`, `CreditCard` and `LineItem`.
- **Used only by OPC, supplier, admin or mailer:** `OrderApproval`, `ChangedOrder`, the `TPA*` classes and all DTDs and XSDs in this component.

## 8. Unconfirmed / open questions
1. **Does OPC validation reject a bad PurchaseOrder?** In effect probably not, because non-fatal errors are only printed and a document with no DOCTYPE passes the type check. Not confirmed at runtime.
2. **Which `EntityCatalog.properties` wins at runtime?** That depends on packaging, which was not verified.
3. **Number formatting.** `Float.toString` output for `TotalPrice` and `UnitPrice` depends on the JDK. For example, values of 1e7 or more are written in exponent form. No legacy sample output is available.
4. **`getLocaleFromString` limits.** It never parses a variant, and it returns null when the input has no `_` (`PKG/XMLDocumentUtils.java:644-678`).
