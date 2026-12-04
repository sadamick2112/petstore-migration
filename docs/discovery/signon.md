# Discovery: signon

> Facts only, taken from static reading of the legacy source. Line references were spot-checked against the source.
> Path abbreviations used throughout:
> - `LS` = `legacy/petstore1.3.1_02/src`
> - `C` = `LS/components/signon/src`
> - `P` = `LS/apps/petstore/src`
>
> Demo credentials appear in legacy files, but their values are not reproduced here.

## 1. Responsibility
- This component handles web-tier authentication through a servlet filter. The filter protects only the URLs listed in `signon-config.xml` (`C/com/sun/j2ee/blueprints/signon/web/SignOnFilter.java:88-100,134-149`).
- It stores credentials (user name and password) in the CMP entity `UserEJB`. The stateless session bean `SignOnEJB` sits in front of it and offers `authenticate` and `createUser` (`C/.../signon/ejb/SignOnEJB.java:71-82`).
- It holds no customer, profile or account data. Petstore code loads those after sign-on (`P/com/sun/j2ee/blueprints/petstore/controller/web/SignOnNotifier.java:113-141`). See [customer.md](customer.md).

## 2. Classes and algorithm

### UserEJB (CMP 2.x entity, local only)
- Interfaces: `UserLocalHome` and `UserLocal`. The primary key is `java.lang.String`, the primary-key field is `userName`, and the abstract schema is `User` (`C/ejb-jar.xml:46-65`).
- CMP fields: `userName` and `password` (`C/.../user/ejb/UserEJB.java:54-58`).
- `ejbCreate(userName, password)` throws `CreateException` in these cases (`UserEJB.java:61-81`, limits at `UserLocal.java:46-47`):
  - the user name is longer than 25 characters,
  - the password is longer than 25 characters,
  - the user name contains `%` or `*`.

  It has no null or empty check.
- `matchPassword(password)` returns `password.equals(getPassword())`. The comparison is plain text and case-sensitive. A null argument causes an NPE (`UserEJB.java:88-90`).
- Finders: `findByPrimaryKey` and `findAllUsers`. The EJB-QL for `findAllUsers` is `Select OBJECT(a) From User a` (`UserLocalHome.java:51-54`; `C/ejb-jar.xml:70-78`).

### SignOnEJB (stateless session, local only)
- `ejbCreate` looks up `java:comp/env/ejb/User` (`SignOnEJB.java:55,59-66`).
- `authenticate(u, p)` calls `findByPrimaryKey(u)` and then `matchPassword(p)`. An unknown user (`FinderException`) returns `false` (`SignOnEJB.java:71-78`).
- `createUser(u, p)` calls `ulh.create(u, p)` (`SignOnEJB.java:80-82`).

### SignOnFilter
Constants are defined at `SignOnFilter.java:71-79`:

| Constant | Value |
|---|---|
| `FORM_SIGNON_URL` | `j_signon_check` |
| `FORM_USER_NAME` / `FORM_PASSWORD` | `j_username` / `j_password` |
| `REMEMBER_USERNAME` | `j_remember_username` |
| `USER_NAME` (session attr) | `j_signon_username` |
| `SIGNED_ON_USER` (session attr) | `j_signon` |
| `ORIGINAL_URL` (session attr) | `j_signon_original_url` |
| `CREATE_USER_URL` | `j_create_user` (no usage found) |
| `COOKIE_NAME` | `bp_signon` |

`init` reads `/WEB-INF/signon-config.xml` through `SignOnDAO` (`SignOnFilter.java:88-100`).

`doFilter` (`SignOnFilter.java:106-152`):
1. `targetURL` is the path after the context root, taken from `getRequestURI()`. The query string is not included (109-114).
2. If `targetURL` is `j_signon_check`, the filter calls `validateSignOn` (116-120).
3. If the session has no `j_signon` attribute, the filter sets it to `false` (123-128).
4. If the user is signed on, the request passes through (130-133).
5. Otherwise the filter checks the protected resources by **exact string equality** of the url-pattern, with no wildcards. On a match it stores `j_signon_original_url = targetURL` in the session and forwards server-side to `/signon.screen` (135-148).
6. Otherwise the request passes through (151).

`validateSignOn` (`SignOnFilter.java:154-207`):
- **Remember me.** If `j_remember_username` is present, the filter adds the cookie `bp_signon=<userName>` with maxAge 2678400 s (31 days). It sets no path or domain and does not encode the value (165-170). If the parameter is absent, the filter deletes the cookie by re-sending it with maxAge 0 (171-183).
- It looks up `java:comp/env/ejb/SignOn` with a raw `InitialContext` and calls `authenticate` (186-187, 209-222).
- **On success:** it sets `j_signon_username` and `j_signon = true`, then calls `sendRedirect(j_signon_original_url)` (188-202). It does not change the session ID and does not clear `ORIGINAL_URL`.
- **On failure:** it redirects to `signon_error.screen` (203-205).

### SignOnDAO and ProtectedResource
- `SignOnDAO` parses `signon-config.xml` with DOM: login page, error page, and each `security-constraint` (name, url-pattern, role names) (`SignOnDAO.java:100-162`).
- The role names are stored (`ProtectedResource.java:48-75`) but never checked. The filter uses only `getURLPattern` (`SignOnFilter.java:135-148`).

### CreateUserServlet (not used by petstore)
- It prints `j_username` and `j_password` to stdout (`CreateUserServlet.java:64-69`).
- Petstore excludes it from the WAR ("exclude CreateUserServlet because we use an Action", `P/build.xml:204-205`), and `web.xml` has no mapping for it.

### Petstore classes that implement sign-on behavior
- **`SignOnNotifier`** is an `HttpSessionAttributeListener` (`P/docroot/WEB-INF/web.xml:86-89`). When `j_signon` becomes true, it:
  - sends `SignOnEvent(userName)`,
  - puts `CustomerLocal` into the session,
  - sets the session LOCALE from the profile's preferred language.

  (`SignOnNotifier.java:94-141`)
- **`SignOnEJBAction`** calls `ShoppingClientFacade.setUserId`, then sets the locale on the state machine and on the cart. It ignores `FinderException`, which happens when the customer does not exist yet (`P/.../controller/ejb/actions/SignOnEJBAction.java:77-97`).
- **`SignOffHTMLAction`**:
  1. saves the locale,
  2. calls `session.invalidate()`,
  3. creates a new session and restores the locale,
  4. calls `PetstoreComponentManager.init(session)`,
  5. returns `ChangeLocaleEvent`.

  It does not touch the `bp_signon` cookie (`P/.../controller/web/actions/SignOffHTMLAction.java:69-82`).
- **`CreateUserHTMLAction`** reads `j_username`, `j_password` and `j_password_2`. It **never compares `j_password_2`** with `j_password`. It sets `j_signon_username` in the session, and returns `CreateUserEvent` only if both values are non-null (`P/.../controller/web/actions/CreateUserHTMLAction.java:76-88`).
- **`CreateUserEJBAction`** calls `SignOn.createUser` and then `scf.setUserId`. Any `CreateException` (duplicate key or validation failure) is rethrown as `DuplicateAccountException("Bad UserName or password")` (`P/.../controller/ejb/actions/CreateUserEJBAction.java:78-103`).
- **`CustomerHTMLAction.doEnd`**, on `CustomerEvent.CREATE`, sets `j_signon = true`. That is how a new user ends up signed on (`P/.../controller/web/actions/CustomerHTMLAction.java:256-264`).
- **`CreateUserFlowHandler`** returns the session's `j_signon_original_url` as the next screen (`P/.../controller/web/flow/handlers/CreateUserFlowHandler.java:64-69`).

## 3. Deployment descriptors

### `C/ejb-jar.xml`
- `UserEJB` is a CMP entity, not reentrant. `SignOnEJB` is a stateless session bean with `ejb-local-ref ejb/User`. Both use `use-caller-identity` (46-99).
- All methods are `<unchecked/>` (102-250).
- Every listed method of both beans is **Required** (251-366).
- There are no env-entries and no roles.

### Petstore descriptors
- **`P/ejb-jar.xml`**: `ShoppingControllerEJB` env-entries map `param/event/SignOnEvent` → `SignOnEJBAction` (62-66) and `param/event/CreateUserEvent` → `CreateUserEJBAction` (82-86). It also has `ejb-local-ref ejb/SignOn` (130-137).
- **`P/sun-j2ee-ri.xml`**, module `signon-ejb.jar` (368-465):
  - JNDI names: `ejb/petstore/signon/User` (372-373) and `ejb/petstore/signon/SignOn` (434-435).
  - IOR `username_password`, realm `default`.
  - The CMP resource `jdbc/petstore/PetStoreDB` has inline demo credentials (458-464).
  - `rolemapping` is empty (45).
- **`P/docroot/WEB-INF/web.xml`**:
  - `SignOnFilter` is mapped to `/*` after `EncodingFilter` (59-79).
  - Listener `SignOnNotifier` (86-89).
  - `ejb-local-ref ejb/SignOn` (241-249) and `ejb/User`, the latter used by the populate tool (294-300).
  - **Session timeout is 15 minutes** (161-163).
  - It has **no `<security-constraint>` and no `<login-config>`**.

### `P/docroot/WEB-INF/signon-config.xml`
- Sign-on page: `signon.screen` (41-43). Failure page: `signon_error.screen` (45-47).
- Protected resources. None of them has a role.

| web-resource-name | url-pattern | Lines |
|---|---|---|
| Customer Screen | `customer.screen` | 50-55 |
| Customer Action | `customer.do` | 58-63 |
| Enter Order Information Screen | `enter_order_information.screen` | 66-71 |
| Sign On Welcome SCreen (sic) | `signon_welcome.screen` | 74-79 |

## 4. Tables & SQL
- The RI generates the table on deploy (`P/sun-j2ee-ri.xml:416-421`):
  `CREATE TABLE "UserEJBTable" ("password" VARCHAR(255), "userName" VARCHAR(255), CONSTRAINT "pk_UserEJBTabl" PRIMARY KEY ("userName"))`.
- CMP SQL statements, all parameterized:
  - store, load, delete, create, deleteTable and findByPrimaryKey (392-415),
  - `findAllUsers` = `SELECT "a"."userName" FROM "UserEJBTable" "a"` (422-430).
- **Passwords are stored in plain text** (`UserEJB.java:79,89`). The column is VARCHAR(255) but the code caps the value at 25 characters.
- Four seed users are defined in `P/docroot/populate/Populate-UTF8.xml:73-84`: `j2ee`, `j2ee-ja`, `shopper`, `j2ee-zh`. All share one demo password. `UserPopulator` loads them through `UserLocalHome` (`P/.../tools/populate/UserPopulator.java:52,98-114`).

## 5. Messaging
None. `SignOnEvent` and `CreateUserEvent` are synchronous in-process WAF events.

## 6. Screens & request mappings
Screens are defined in `P/docroot/WEB-INF/screendefinitions_en_US.xml`:

| Screen | Body | Lines |
|---|---|---|
| `signon` | `/signon.jsp` | 162-168 |
| `signon_error` | `/signon_failed.jsp` | 186-192 |
| `signon_welcome` | `/main.jsp` (protected) | 153-160 |
| `signoff` | `/signoff.jsp` | 145-151 |
| `create_customer` | `/create_customer.jsp` | 110-117 |
| `signon_create` | `/create_user.jsp`, which **does not exist** in `P/docroot` | 178-184 |
| `duplicate_account` | `/duplicate_account.jsp` | 170-174 |

**Sign on.** The `signon.jsp` form `existingcustomer` POSTs to `j_signon_check` with `j_username`, `j_password` and `j_remember_username` (`P/docroot/signon.jsp:53-128`).
- If the `bp_signon` cookie exists, the user name is pre-filled from it and the checkbox is checked.
- Otherwise the user name and password fields are **pre-filled with the demo account** (91-109).

**Sign-in link.** The banner shows "Sign out" (`signoff.do`) when `j_signon == true`, and otherwise "Sign in" (`signon_welcome.screen`) (`P/docroot/banner.jsp:66-67`).

**Sign off.** `signoff.do` runs `SignOffHTMLAction` and leads to `signoff.screen` (`mappings.xml:82-84`). The `signoff.jsp` page says "You are signed out." (45-50).

**Create account.**
1. The `signon.jsp` form `newcustomer` POSTs `j_username`, `j_password` and `j_password_2` to `createuser.do` (131-183).
2. `createuser.do` runs `CreateUserHTMLAction` and leads to `create_customer.screen` (`mappings.xml:86-88`).
3. `CreateUserEvent` is handled by `CreateUserEJBAction` (58-61). `DuplicateAccountException` leads to `duplicate_account.screen` (109).
4. `create_customer.jsp` POSTs to `createcustomer.do`, which runs `CustomerHTMLAction` with `CreateUserFlowHandler` and returns to `ORIGINAL_URL` (`mappings.xml:90-93`).

Localized copies of these JSPs exist under `P/docroot/ja/` and `P/docroot/zh/`.

## 7. Dependencies
- **Depends on:** only J2EE APIs (servlet, EJB, JNDI, JAXP DOM), plus the datasource `jdbc/petstore/PetStoreDB`.
- **Used by:**
  - Petstore `SignOnNotifier`, `CreateUserHTMLAction`, `CustomerHTMLAction`, `CreateUserFlowHandler`, `SignOnEJBAction`, `CreateUserEJBAction` and `UserPopulator`.
  - Descriptors: `web.xml`, `P/ejb-jar.xml`.
- Sign-on indirectly drives loading of the customer and profile (`SignOnNotifier.java:133-141`).

## 8. Unconfirmed / open questions
1. `mappings.xml:53-56` maps `SignOffEvent` → `SignOffEJBAction`, but **neither class exists** in the tree (verified with `find`). `SignOffHTMLAction` returns a `ChangeLocaleEvent` instead. This looks like a dead mapping. Its runtime effect has not been confirmed.
2. Screen `signon_create` references a missing `/create_user.jsp`. It is not known whether that screen is reachable.
3. A POST to `j_signon_check` without first visiting a protected URL leads to `sendRedirect(null)` (`SignOnFilter.java:200-201`). The result depends on the container.
4. Query strings on protected URLs are lost on the redirect after sign-on (`SignOnFilter.java:110-114`).
5. `targetURL` assumes a single-segment context root. Behavior for paths under `ja/` or `zh/` has not been confirmed.
6. A null `j_password` would cause an NPE in `matchPassword`. How that error reaches the user has not been confirmed.
7. The cookie path defaults to the container's choice, and the cookie value is not URL-encoded.
