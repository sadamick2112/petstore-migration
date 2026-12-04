# Discovery: customer (with contactinfo, address, creditcard)

> Facts only, from static reading of the legacy source. Line references were spot-checked against the source.
> `LS` = `legacy/petstore1.3.1_02/src`, `CU` = `LS/components/customer/src`, `P` = `LS/apps/petstore/src`.
> The legacy descriptors contain demo credentials. Their values are not reproduced here.

## 1. Responsibility
- The component holds the persistent customer record, keyed by the sign-on user id.
- The record forms a tree. A Customer has one Account and one Profile. An Account has a status, one ContactInfo and one CreditCard. A ContactInfo has one Address. Evidence: `CU/ejb-jar.xml:264-370`, `CU/com/sun/j2ee/blueprints/customer/ejb/CustomerEJB.java:57-65`.
- Creating a Customer creates the whole tree, with defaults:
  - The Customer gets an Account with status `"active"` and a Profile with default values (`CustomerEJB.java:74-89`).
  - The Account gets an empty ContactInfo and an empty CreditCard (`.../customer/account/ejb/AccountEJB.java:80-94`).
  - The ContactInfo gets an empty Address (`LS/components/contactinfo/src/com/sun/j2ee/blueprints/contactinfo/ejb/ContactInfoEJB.java:81-91`).
- `customer-ejb.jar` bundles the contactinfo and creditcard classes and declares all 6 beans (`CU/build.xml:81-110`; `CU/ejb-jar.xml:46-262`).

## 2. Classes

### Entity beans
All six are CMP 2.x entity beans with **local interfaces only**. All have `reentrant=False` and `use-caller-identity`.

| EJB | PK | CMP fields | Home methods |
|---|---|---|---|
| CustomerEJB (`CU/ejb-jar.xml:46-89`) | `String userId` | `userId` | `create(userId)`, `findByPrimaryKey`, `findAllCustomers` (`CustomerLocalHome.java:47-51`) |
| AccountEJB (`:229-262`) | `Object` (container-generated) | `status` | `create(String)`, `create(String, ContactInfoLocal, CreditCardLocal)`. Constants `Active="active"`, `Disabled="disabled"` (`AccountLocalHome.java:48-56`). `Disabled` is never used. |
| ProfileEJB (`:90-121`) | `Object` | `preferredLanguage`, `favoriteCategory`, `myListPreference` (boolean), `bannerPreference` (boolean) (`ProfileEJB.java:52-62`) | `create(...)`. Defaults: `"en_US"`, `null`, `true`, `true` (`ProfileLocalHome.java:44-52`) |
| ContactInfoEJB (`:150-188`) | `Object` | `familyName`, `givenName`, `telephone`, `email` | Three `create` overloads, `getData()` (`ContactInfoEJB.java:129-137`) |
| AddressEJB (`:189-228`) | `Object` | `streetName1`, `streetName2`, `city`, `state`, `zipCode`, `country` | Three `create` overloads, `getData()` |
| CreditCardEJB (`:122-149`) | `Object` | `cardNumber`, `cardType`, `expiryDate` | Three `create` overloads. `getExpiryMonth()` returns the text before `/` (default `"01"`). `getExpiryYear()` returns the text after `/` (default `"2010"`). Source: `CreditCardEJB.java:88-115` |

### Relationships
All relationships are one-to-one and unidirectional, with `cascade-delete` (`CU/ejb-jar.xml`):

| From | Field | To | Lines |
|---|---|---|---|
| Customer | `account` | Account | 265-285 |
| Customer | `profile` | Profile | 307-327 |
| Account | `contactInfo` | ContactInfo | 328-348 |
| Account | `creditCard` | CreditCard | 349-369 |
| ContactInfo | `address` | Address | 286-306 |

### Value objects
- `Address` (`LS/components/address/.../Address.java`)
- `ContactInfo` (`.../ContactInfo.java`)
- `CreditCard` (`.../CreditCard.java`)
- `ProfileInfo`, which is Serializable (`.../customer/profile/ejb/ProfileInfo.java:40-81`)

There are no DAOs.

## 3. Deployment descriptors
- **`CU/ejb-jar.xml`**
  - EJB-QL: `findAllCustomers` = `Select OBJECT(a) From Customer a` (80-88).
  - There are no env-entries and no roles. Every method is `<unchecked/>` (372-674).
  - Every `container-transaction` is **Required** (675-1490). Some entries for CreditCardEJB are duplicated.
- **`P/sun-j2ee-ri.xml`** (module `customer-ejb.jar` at line 63)
  - JNDI names follow the pattern `ejb/petstore/customer/{CreditCard,Address,ContactInfo,Account,Customer,Profile}` (lines 67, 120, 173, 230, 275, 325).
  - CustomerEJB's `ejb/Profile` reference has **no RI mapping**. Only `ejb/Account` is mapped (276-279).
  - The cmpresource is `jdbc/petstore/PetStoreDB`, with inline demo credentials (360-366).
- **`P/ejb-jar.xml`**
  - `param/event/CustomerEvent` maps to `CustomerEJBAction` (67-71).
  - The facade declares `ejb/Customer` (151-157).
  - `createCustomer` and `getCustomer` are Required.
- **`P/docroot/WEB-INF/web.xml`** declares local refs to all six beans. The PopulateServlet uses them (251-293).

## 4. Tables & SQL
The RI generates every table. `create-table-deploy` and `delete-table-undeploy` are both true (`P/sun-j2ee-ri.xml`).

| Table | Columns | PK | Line |
|---|---|---|---|
| `CustomerEJBTable` | `_account___PMPrimaryKey` LONGINT, `_profile___PMPrimaryKey` LONGINT, `userId` VARCHAR(255) | `userId` | 308 |
| `AccountEJBTable` | `__PMPrimaryKey`, `__reverse_account_userId`, `_contactInfo___PMPrimaryKey`, `_creditCard___PMPrimaryKey`, `status` | `__PMPrimaryKey` | 267 |
| `ProfileEJBTable` | `__PMPrimaryKey`, `__reverse_profile_userId`, `bannerPreference` BOOLEAN, `favoriteCategory`, `myListPreference` BOOLEAN, `preferredLanguage` | `__PMPrimaryKey` | 354 |
| `ContactInfoEJBTable` | `__PMPrimaryKey`, `__reverse_contactInfo___PMPrimaryKey`, `_address___PMPrimaryKey`, `email`, `familyName`, `givenName`, `telephone` | `__PMPrimaryKey` | 222 |
| `AddressEJBTable` | `__PMPrimaryKey`, `__reverse_address___PMPrimaryKey`, `city`, `country`, `state`, `streetName1`, `streetName2`, `zipCode` | `__PMPrimaryKey` | 165 |
| `CreditCardEJBTable` | `__PMPrimaryKey`, `__reverse_creditCard___PMPrimaryKey`, `cardNumber`, `cardType`, `expiryDate` | `__PMPrimaryKey` | 112 |

- No foreign-key constraints are declared. All SQL is parameterized.
- **Sensitive data.** The card number, type and expiry, and all personal data, are stored as plain VARCHAR(255). Nothing is masked or encrypted.
- The web action stores the expiry date as `"<month>/<year>"` (`P/com/sun/j2ee/blueprints/petstore/controller/web/actions/CustomerHTMLAction.java:175`).
- **Seed data.** There are 4 customers: `shopper`, `j2ee`, `j2ee-ja` and `j2ee-zh` (`P/docroot/populate/Populate-UTF8.xml:86-203`). The populators load them through the CMP homes (`P/com/.../tools/populate/*Populator.java`). The seed data uses demo card values.

## 5. Messaging
None. The ContactInfo and CreditCard value objects also travel in the order XML. See [purchaseorder.md](purchaseorder.md).

## 6. Screens & request mappings
Mappings (`P/docroot/WEB-INF/mappings.xml`):
- `createuser.do` → `CreateUserHTMLAction` → `create_customer.screen` (86-88).
- `createcustomer.do` → `CustomerHTMLAction` + `CreateUserFlowHandler`, which returns to `ORIGINAL_URL` (90-93).
- `customer.do` → `CustomerHTMLAction` → `customer.screen` (95-97). This mapping is protected.
- `CustomerEvent` → `CustomerEJBAction` (63-66).
- `DuplicateAccountException` → `duplicate_account.screen` (109).

Screens (`screendefinitions_en_US.xml`):
- `update_customer` → `/edit_customer.jsp` (92-99)
- `create_customer` → `/create_customer.jsp` (110-117)
- `customer` → `/customer.jsp` (128-135)

`signon-config.xml` protects `customer.screen` and `customer.do`. It does **not** protect `update_customer.screen`, `createuser.do` or `createcustomer.do`.

JSPs:
- **`create_customer.jsp`** POSTs `action=create` to `createcustomer.do` (46-47).
  - The contact fields use the `_a` suffix. The form also has card and profile fields, and comes pre-filled with demo values.
  - The card-type option has **value `"Meow Club"` but shows the label "Meow Card"** (146).
  - Expiry years run 2001–2004.
- **`edit_customer.jsp`** POSTs `action=update` to `customer.do` (49-50).
  - The card-type option is `"Meow Card"` (232). Expiry years run 2002–2005.
  - It puts the full card number in the input value (212-218).
- **`customer.jsp`** is a read-only view. It shows the **full card number** via `c:out` (131-133) and links to `update_customer.screen`.
- Other pages that read customer data:
  - `enter_order_information.jsp` pre-fills billing and shipping from `customer.account.contactInfo`.
  - `mylist.jsp` and `advice_banner.jsp` read the profile preferences.

Actions:
- **`CustomerHTMLAction`**
  - Builds the CREATE or UPDATE event (86-107).
  - If contact fields are missing, it sets the request attribute `MISSING_FORM_DATA_EXCEPTION_KEY` and returns a **null** ContactInfo (245-249). **No code reads that attribute** (verified by grep).
  - The card checks for type, month and year all test `creditCardNumber`, which looks like a copy-paste bug (148-170).
  - The missing-field lists for card and profile are built and then discarded.
  - On CREATE, `doEnd` sets `j_signon=true` in the session (256-266).
- **`CustomerEJBAction`**
  - CREATE calls `scf.createCustomer(userId)` and then `updateCustomer`. UPDATE calls only `updateCustomer` (`.../ejb/actions/CustomerEJBAction.java:84-93`).
  - `updateCustomer` copies the fields onto the entity beans and sets `"locale"` (101-145).
  - A `FinderException` is swallowed (104-108).
- **`ShoppingClientFacadeLocalEJB`**
  - `getCustomer()` calls `findByPrimaryKey(userId)`.
  - `createCustomer(userId)` calls `home.create` (`.../controller/ejb/ShoppingClientFacadeLocalEJB.java:104-130`).
- **`SignOnNotifier`** puts `CustomerLocal` into the session as `customer` and sets the locale from the profile (`.../web/SignOnNotifier.java:133-141`).

## 7. Dependencies
- **Depends on:**
  - xmldocuments, used by the value objects
  - servicelocator (ContactInfoEJB). The manifest lists `xmldocuments.jar servicelocator.jar` (`CU/ejb-jar-manifest.mf:2`).
- **Used by:**
  - petstore: the facade, `CustomerEJBAction`, `SignOnEJBAction`, `CustomerHTMLAction`, the order classes, `PetstoreComponentManager`, `SignOnNotifier`, the populators and the JSPs.
  - OPC, supplier and purchaseorder use the address, contactinfo and creditcard value classes (out of scope).

## 8. Unconfirmed / open questions
1. **Null ContactInfo.** A null ContactInfo still reaches `CustomerEJBAction.updateCustomer`. That would most likely throw an NPE and produce a 500. Not run.
2. **Missing `ejb/Profile` mapping.** It is unconfirmed whether the RI resolves this reference through `ejb-link` alone.
3. **Card-type and expiry mismatch.** The create screen and the edit screen use different card-type values. The seed expiry `"04/04"` matches no year option on the edit screen. How the WAF `select` tag renders an unmatched value is unconfirmed.
4. **`update_customer.screen` is not protected.** What an anonymous user would see there is unconfirmed. There is no customer in that case, so EL would render empty values.
5. **Localized JSPs.** The `ja/` and `zh/` copies were not compared line by line.
