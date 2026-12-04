# Discovery: WAF (Web Application Framework)

> These are facts only, taken from a static reading of the legacy source. Line references were spot-checked against the source.
>
> Path abbreviations used throughout:
> - `W` = `legacy/petstore1.3.1_02/src/waf/src`
> - `WC` = `W/controller/com/sun/j2ee/blueprints/waf`
> - `WT` = `W/view/template/com/sun/j2ee/blueprints/waf/view/template`
> - `WG` = `W/view/taglibs/com/sun/j2ee/blueprints/taglibs/smart`
> - `P` = `legacy/petstore1.3.1_02/src/apps/petstore/src`

## 1. Responsibility
WAF is the MVC front-controller framework that petstore is built on. A request moves through it like this:

1. **`*.do` → `MainServlet`.** The servlet hands the request to `RequestProcessor` (`WC/controller/web/RequestProcessor.java:117-145`), which:
   1. matches the **last path segment** of the URI against the `url-mapping` entries (119-126);
   2. instantiates the mapped `HTMLAction` and calls `doStart`, then `perform`, which returns an `Event` (127-131);
   3. looks up the event mapping and sets the EJB action class name on the event (135-138);
   4. calls `WebController.handleEvent` (139-141);
   5. calls `action.doEnd` (143).
2. **Web controller → EJB controller.** `WebController.handleEvent` calls `EJBControllerLocal.processEvent` on a stateful bean. That runs `StateMachine.processEvent`, which instantiates the EJB action once, caches it, and then calls `init`, `doStart`, `perform` and `doEnd` (`WC/controller/ejb/StateMachine.java:92-116`).
3. **Next screen.** `ScreenFlowManager.forwardToNextScreen` takes the next screen either from the static `screen` attribute or from a `FlowHandler`, then forwards to `"/" + screen` (`WC/controller/web/flow/ScreenFlowManager.java:119-158`).
4. **`*.screen` → `TemplateServlet`.** It resolves the locale and the screen, puts `Screen` in the request, and forwards to the template JSP (`WT/TemplateServlet.java:146-254`).
5. **Template rendering.** The template uses `<template:insert>` to include JSP parts, or to print direct values (`WT/tags/InsertTag.java:94-106`).

## 2. Classes

### Web controller
| Class | Facts |
|---|---|
| `MainServlet` (`WC/controller/web/MainServlet.java`) | `init` reads `default_locale` and parses `/WEB-INF/mappings.xml`. It stores the URL and event mappings, the `RequestProcessor` and the `ScreenFlowManager` in the ServletContext (79-152). `doGet` delegates to `doPost` (97-106). If the session has no LOCALE, it sets the default (111-113). It catches `Throwable` and looks up the exception screen. With no mapping, it calls `printStackTrace` and throws `ServletException("MainServlet: unknown exception: …")`. Otherwise it sets `javax.servlet.jsp.jspException` and forwards (117-128). |
| `RequestProcessor` | Loads the action with `loadClass(...).newInstance()` and swallows any failure to stderr (152-166). If `perform` returns null, it skips the EJB tier (133). |
| `DefaultWebController` | `handleEvent` is `synchronized`. Petstore uses its own `ShoppingWebController` instead (see below). |
| `DefaultComponentManager` | Gets the web controller from the context attribute, or instantiates it from JNDI `param/WebController` (77-92). `getEJBController` does **not** cache the bean (94-107). `sessionDestroyed` swallows exceptions (127-139). |
| `URLMappingsXmlDAO` | DOM parser for `mappings.xml`. See §3. |
| `ScreenFlowManager` | A flow-handler exception is swallowed, `currentScreen` stays `""`, and the forward goes to `/` (148-150, 157). `getExceptionScreen(Throwable)` walks a **HashMap** of mappings using `isAssignableFrom`, so when several match, the winner is not deterministic. It logs "Checking exception" to stderr on each check (164-183). |
| `ChangeLocaleHTMLAction` | Reads the `locale` parameter. If valid, it sets the session LOCALE and returns `ChangeLocaleEvent`. Otherwise it throws `HTMLActionException` (`WC/controller/web/action/actions/ChangeLocaleHTMLAction.java:68-84`). |
| `ClientStateFlowHandler` | Returns the `referring_screen` parameter as the next screen. Before that, it **Base64-decodes and Java-deserializes** (`ObjectInputStream.readObject`) every `<cacheId>_attribute_<key>` parameter into request attributes. Errors only go to stderr (`WC/controller/web/flow/handlers/ClientStateFlowHandler.java:70-101`). |
| `WebKeys` | Attribute-name constants. `EJB_CONTROLLER` contains a trailing space (`WC/controller/web/util/WebKeys.java:65`). |

### EJB tier
- `EJBControllerLocalEJB` is a stateful bean with container-managed transactions. `processEvent` is Required (`W/ejb-jar.xml:50-73`).
- `StateMachine` is Serializable. It holds a per-bean `attributeMap` and caches action instances in `actionMap`.
- `EJBActionSupport` and the WAF `ChangeLocaleEJBAction` (`machine.setAttribute("locale", …)`).
- Events: `Event`, `EventSupport`, `EventResponse` and `ChangeLocaleEvent` (in `WC/event/impl`).
- Exceptions:
  - `EventException` (checked).
  - `AppException` and `GeneralFailureException` (both runtime). `GeneralFailureException.getThrowable()` has no null check.

### How petstore extends WAF
- `ShoppingControllerEJB extends EJBControllerLocalEJB`. It stores the facade under `shoppingClientFacade` (`P/com/sun/j2ee/blueprints/petstore/controller/ejb/ShoppingControllerEJB.java:69-76`).
- `PetstoreComponentManager extends DefaultComponentManager`. It **does** cache the controller in the session (`P/.../controller/web/PetstoreComponentManager.java:124-139`).
- `ShoppingWebController` is a single application-wide instance stored in the ServletContext. Its `handleEvent` is **`synchronized`**, so events from every user are serialized through one lock (`P/.../controller/web/ShoppingWebController.java:77-78,92-97`).

### View template: `TemplateServlet` (`WT/TemplateServlet.java`)
- **`init` (81-132).** Reads `locales` and loads `/WEB-INF/screendefinitions_<locale>.xml` for each. These are parsed once and never reloaded.
- **Locale resolution (157-166).** The request parameter `locale` wins. Otherwise the session LOCALE is used. If the resolved locale has no screens, it falls back to `default_locale`.
- **Screen name (169-173).** The text between the last `/` and the last `.` of the URI.
- **`PREVIOUS` handling (175-230).** Saves and restores the previous screen, and optionally its parameters and attributes. The code uses `Enumeration enum`, which **does not compile on Java 5 and later** (222-224).
- **Unknown screen (248-252).** Writes `"Error: Definition for screen <name> not found"`, unescaped, with charset `8859_1`.
- **`insertTemplate`.** Looks up `java:comp/UserTransaction` and wraps **every page render in `ut.begin()` / `ut.commit()`** (267-293).
- **Other template classes.** `Screens`, `Screen`, `Parameter` and `ScreenDefinitionDAO` hold and parse the screen definitions. `InsertTag` prints `direct` values without escaping and swallows exceptions (`WT/tags/InsertTag.java:96-104`).

### Tag library (`waftags.tld`, `template.tld`)
- No WAF tag HTML-escapes its output.
- Petstore escapes values by passing them through JSTL `c:out` inside the tag bodies.

| Tag | Class | Renders |
|---|---|---|
| `template:insert` | `InsertTag` | A JSP include, or the direct value printed raw |
| `waf:form` | `FormTag` | A `<script>` with `validate_<name>()`, which alerts "`<field> is empty.`", followed by the `<form onSubmit=…>` (`WG/FormTag.java:79-122`) |
| `waf:input` / `waf:name` / `waf:value` | `InputTag`, … | An `<input>` element. Fields with `validation` set are registered with the form. |
| `waf:select` / `waf:option` / `waf:selected` | `SelectTag`, … | A `<select>` with options sorted by value (TreeMap). Non-editable selects print only the selected text. |
| `waf:checkbox` / `waf:checked` | `CheckboxTag`, `CheckedTag` | A checkbox. The inversion logic in both classes makes a body of `"true"` render as checked. |
| `waf:cache` | `CacheTag` | Caches the body HTML under the key `requestURL#name?queryString` in the chosen scope, for `duration` ms, using `System.currentTimeMillis()`. Expired entries are replaced but never removed, so the cache has **no size limit** (`WG/CacheTag.java:67-158`). |
| `waf:client_cache_link` / `waf:param` | `ClientStateTag`, … | A POST form whose hidden fields hold the request parameters and the **Java-serialized, Base64-encoded request attributes** (`ClientStateTag.java:123-232`). Setter bug: `setEncodeRequestParameters` assigns `encodeRequestAttributes` (111-113). |

**Usage counts in petstore JSPs:**

| Tag | Uses |
|---|---|
| `waf:option` | 166 |
| `waf:input` | 99 |
| `waf:value` | 81 |
| `waf:select` / `waf:selected` | 39 each |
| `template:insert` | 21 |
| `waf:form` | 12 |
| `waf:checkbox` / `waf:checked` | 9 each |
| `waf:client_cache_link` / `waf:param` | 9 each |
| `waf:cache` | 7 |
| `waf:name` | 3 |

### Utilities
`I18nUtil` provides:
- `formatCurrency` and `formatNumber`, which take a `double`.
- `parseKeywords`, which uses `BreakIterator`.
- `getLocaleFromString`, which never parses a variant.

Source: `WC/util/I18nUtil.java`.

## 3. Config file formats

**`mappings.xml`**, parsed by `URLMappingsXmlDAO`:
- **`<url-mapping url screen isAction useFlowHandler>`**
  - Child `<web-action-class>`.
  - Optional `<flow-handler class>` containing `<handler-result result screen>`.
  - `isAction` is read but not used. A missing action class is loaded as `""`, and the resulting error is swallowed.
- **`<event-mapping>`** with `<event-class>` and `<ejb-action-class>`.
- **`<exception-mapping exception-class screen>`.**
- **`requiresSignin` is declared but never read.** WAF does not enforce sign-in (`WC/controller/web/URLMappingsXmlDAO.java:81,219,226`).
- **Parse errors** are printed and the parser returns null, which leads to an NPE later (111-124).

**`screendefinitions_<locale>.xml`:**
- `<default-template>`
- `<template name><url>`
- `<screen name [template]>` with `<parameter key value [direct]>` children
- When a screen or parameter is duplicated, the first one wins.

**WAF's own files:**
- `W/docroot/WEB-INF/*.xml` and the WAF demo JSPs are a standalone demo. **Petstore's build excludes them** (`P/build.xml:172-176`).
- `W/docroot/WEB-INF/xml/*` and `waf_*runtime.xml` are older formats that nothing loads.

**What petstore packages:**
- `waf-web.jar`, `waf-ejb-client.jar`, and the TLDs from the WAF docroot.
- `waf-ejb.jar` is unjarred into `petstore-ejb.jar` (`P/build.xml:173-182,214,239-243`).

## 4. Tables & SQL
None. The only data-tier contact is the `UserTransaction` around page rendering.

## 5. Messaging
None. WAF "events" are in-process, synchronous, Serializable objects.

## 6. Mechanism details
**Where state lives:**

| Scope | Keys |
|---|---|
| ServletContext | `URL_MAPPINGS`, `EVENT_MAPPINGS`, `REQUEST_PROCESSOR`, `SCREEN_FLOW_MANAGER`, `WEB_CONTROLLER` |
| Session | `LOCALE`, `COMPONENT_MANAGER`, `EJB_CONTROLLER` (written by petstore), `PREVIOUS_SCREEN`, cache entries (session scope) |
| Request | `CURRENT_SCREEN`, `javax.servlet.jsp.jspException`, attributes deserialized from client state |

**Swallowed errors:** action creation, the flow handler, EJB action loading, `InsertTag`, and session destroy.

**No `<error-page>`** is declared in either `web.xml`.

**URL handling:**
- The routing key is the last path segment only, so any prefix directory is ignored (`RequestProcessor.java:122-125`; `TemplateServlet.java:169-173`).
- The sign-on filter, by contrast, compares the full path after the context root. See audit.md for why that matters.

## 7. Dependencies
- **WAF depends on:**
  - servicelocator (the web singleton)
  - util/tracer
  - `LS/lib/base64/base64.jar` (`org.apache.commons.codec.base64`, a pre-release)
  - J2EE 1.3 APIs: Servlet 2.3, JSP tags, EJB 2.0 local, JTA, JNDI
- **WAF's own `mappings.xml`** names a petstore exception class.
- **Who uses WAF:** only petstore. It uses `MainServlet`, `TemplateServlet`, `EJBControllerLocalEJB`, `StateMachine`, the action support classes, `ChangeLocaleHTMLAction`, `ClientStateFlowHandler` (on `changelocale.do`), `ChangeLocaleEvent`, `GeneralFailureException`, `I18nUtil`, `WebKeys` and `DefaultComponentManager`.

## 8. Unconfirmed / open questions
1. **Exception unwrapping.** It is not known whether mapped runtime exceptions thrown inside the stateful EJB reach `MainServlet` unwrapped or wrapped in `EJBException`. This decides whether `exception-mapping` matches them.
2. **TLD location.** The TLDs are resolved by the path `/WEB-INF/waftags.tld`, and the `<uri>` element is empty. This depends on the container.
3. **Old XML in the WAR.** It is not confirmed whether `W/docroot/WEB-INF/xml/*.xml` ends up in the petstore WAR. The exclude pattern `**/WEB-INF/*.xml` may not match subfolders.
4. **Purpose of the `UserTransaction` around rendering.** The code does not document why it is there.
