# Technology Guide — Legacy and Modern Pet Store

This guide explains every technology in the legacy Java Pet Store 1.3.1_02 and in the migrated application,
how each one is used in this project, and which modern technology replaces which legacy one.

**Status legend** (keep these current as ADRs are accepted):
- **Decided** — accepted in an ADR (link it).
- **Proposed** — planned, but not yet confirmed in an ADR.
- **Optional** — attempt only if time allows.
- **Out of scope** — listed for completeness; a follow-up item.

> Legacy details were verified in Phase 1 discovery (2026-12-04); see `docs/discovery/`. Statuses match ADRs
> 0001–0027 (Phase 2 interview and Phase 3 design review, 2026-12-05). Modern-side details are in `design-spec.md`.

---

## 1. Replacement map at a glance

| Concern | Legacy (J2EE 1.3, ~2002) | Modern (Java 21, Spring Boot) | Relationship | Status |
|---|---|---|---|---|
| Language / runtime | J2SE 1.4.1 (documented platform; `build.xml` sets no source/target) | Java 21 (LTS) | Replaces | Decided ([ADR-0001](adr/0001-platform-and-dependency-baseline.md)) |
| Build | Apache Ant (`build.xml`) | Apache Maven + Maven Wrapper | Replaces | Decided ([ADR-0001](adr/0001-platform-and-dependency-baseline.md)) |
| Packaging / runtime host | EAR deployed to J2EE 1.3 application server, context root `/petstore` | Executable Spring Boot JAR, embedded Tomcat, context path `/petstore`; `/` → `main.screen` | Replaces | Decided ([ADR-0001](adr/0001-platform-and-dependency-baseline.md), [ADR-0027](adr/0027-context-root-and-landing.md)) |
| Application framework | J2EE platform services (EJB container, JNDI, descriptors) | Spring Boot 3.5.x, last 3.x patch pinned at scaffold time (dependency injection, auto-configuration); past open-source support, upgrade to 4.x is a follow-up | Replaces | Decided ([ADR-0001](adr/0001-platform-and-dependency-baseline.md)) |
| Modular structure | Separate components (catalog, customer, cart, …) packaged as EJB/web modules | Spring Modulith modules `catalog`, `customer`, `signon`, `cart`, `order` + `shared` | Replaces | Decided ([ADR-0002](adr/0002-module-boundaries.md)) |
| Web request handling | Servlets + WAF front controller (`mappings.xml`) | Spring MVC controllers on the legacy `*.screen`/`*.do` URLs | Replaces | Decided ([ADR-0003](adr/0003-ui-thymeleaf-legacy-urls-bundles.md)) |
| Views | JSP + custom tags + WAF screen templates (`screendefinitions*.xml`) | Thymeleaf templates + layout fragments, one template set | Replaces | Decided ([ADR-0003](adr/0003-ui-thymeleaf-legacy-urls-bundles.md)) |
| HTTP API | None (HTML only) | REST endpoints under `/api/v1` (Spring MVC + Jackson JSON), same session auth and CSRF | New (deviation) | Decided ([ADR-0004](adr/0004-rest-api.md)) |
| Business logic | Session beans (stateless and stateful) | Spring `@Service` beans | Replaces | Decided ([ADR-0001](adr/0001-platform-and-dependency-baseline.md)) |
| Shopping cart state | Stateful session bean | Serializable session-scoped Spring bean (insertion-ordered) | Replaces | Decided ([ADR-0020](adr/0020-cart-behavior.md)) |
| Persistence (entities) | EJB 2.0 CMP entity beans with container-managed relationships | JPA entities (Hibernate) + Spring Data repositories | Replaces (JPA is CMP's successor) | Decided ([ADR-0005](adr/0005-persistence-h2-jpa-flyway.md)) |
| Persistence (catalog reads) | DAO classes using raw JDBC and per-database SQL | Spring Data JPA queries (no `JdbcClient`) | Replaces | Decided ([ADR-0005](adr/0005-persistence-h2-jpa-flyway.md)) |
| Database | Cloudscape (embedded Java DB bundled with the J2EE SDK), RMI XA datasource `jdbc/petstore/PetStoreDB` | H2 in-memory (tests) / file (local) database | Replaces | Decided ([ADR-0005](adr/0005-persistence-h2-jpa-flyway.md)) |
| Schema and seed data | Catalog tables: `PopulateServlet` (`/Populate`, HTTP) from `PopulateSQL.xml` + `Populate-UTF8.xml`; CMP tables: created by the RI on deploy | Flyway versioned migrations; seed in a dev/test-only location | Replaces | Decided ([ADR-0005](adr/0005-persistence-h2-jpa-flyway.md)) |
| Transactions | Container-managed transactions (descriptor attributes) | Spring `@Transactional` | Replaces | Decided ([ADR-0005](adr/0005-persistence-h2-jpa-flyway.md)) |
| Service lookup | JNDI + ServiceLocator pattern | Constructor dependency injection | Removed (no longer needed) | Decided ([ADR-0001](adr/0001-platform-and-dependency-baseline.md)) |
| ID generation | UniqueIdGenerator / Counter entity bean | Database sequence via JPA; ID string `"1001"+n` | Replaces | Decided ([ADR-0006](adr/0006-order-id-sequence.md)) |
| Async order hand-off | JMS queue send (AsyncSender) to the Order Processing Center | Spring Modulith application events + JPA event publication registry; stub OPC adapter | Replaces | Decided ([ADR-0007](adr/0007-order-handoff-modulith-event.md)) |
| Message format | XML documents validated by DTDs (`xmldocuments`) | Java record event internally; PurchaseOrder 1.1 XML (DTD-valid, XXE-hardened, JDK JAXP) at the OPC edge | Replaces | Decided ([ADR-0007](adr/0007-order-handoff-modulith-event.md)) |
| Authentication | Custom SignOn component: `SignOnFilter` + `SignOnEJB`/`UserEJB` + `signon-config.xml` (4 protected URLs) | Spring Security form login on the legacy sign-on URLs | Replaces | Decided ([ADR-0009](adr/0009-authentication-and-sign-up.md), [ADR-0010](adr/0010-protected-pages-and-path-matching.md), [ADR-0011](adr/0011-csrf-and-post-for-state-changes.md)) |
| Password storage | Plaintext, compared with `String.equals` (AUD-13) | BCrypt hashes | Replaces (improvement) | Decided ([ADR-0012](adr/0012-password-hashing-and-registration-rules.md)) |
| Card data at rest | Plaintext card number, shown in full (AUD-17, AUD-18) | AES-GCM (JDK `javax.crypto`, no dependency), key from env var; masked display | Replaces (improvement) | Decided ([ADR-0013](adr/0013-card-data-encrypted-and-masked.md)) |
| Images | 42 legacy GIFs (not redistributable) | Generated, labeled placeholder tiles at the same paths and sizes (plus `fish1.jpg`), committed; the originals only through the local-only `legacy-images` profile; SVG home image map (the legacy `splash.gif` image map instead, with `legacy-images` only) | Replaces | Decided ([ADR-0025](adr/0025-placeholder-images.md); AI-generated images dropped 2026-12-05) |
| Catalog caching | `<waf:cache>` 300 s HTML fragment cache (AUD-58) | None | Removed | Decided ([ADR-0019](adr/0019-catalog-browse-search-paging.md)) |
| Validation | Hand-written checks in web actions and EJBs; client-side JavaScript only for required fields | Jakarta Bean Validation (`@NotBlank`, `@Email`, …); one option list for create and edit | Replaces | Decided ([ADR-0016](adr/0016-server-side-form-validation.md)) |
| Demo credential pre-fill | `signon.jsp` and `create_customer.jsp` pre-fill demo values in every deployment | Only when `petstore.demo-prefill=true` (dev/test) | Replaces (restricted) | Decided ([ADR-0026](adr/0026-demo-credential-prefill.md)) |
| Internationalization | No resource bundles: per-locale screen definitions and JSP copies for en_US, ja_JP, zh_CN, plus locale-keyed catalog rows with per-locale prices | Spring `MessageSource` bundles for en_US, ja_JP, zh_CN + locale-specific data | Replaces | Decided ([ADR-0003](adr/0003-ui-thymeleaf-legacy-urls-bundles.md), [ADR-0018](adr/0018-locale-selection-and-catalog-gaps.md)) |
| Configuration | Deployment descriptors (`web.xml`, `ejb-jar.xml`, `application.xml`, vendor XML) | Annotations + `application.yml` with profiles (`dev`, `test`, `prod`; `dev` when none is set) | Replaces | Decided ([ADR-0005](adr/0005-persistence-h2-jpa-flyway.md), [ADR-0014](adr/0014-transport-cookies-secrets-logging.md), [ADR-0028](adr/0028-default-profile-dev.md)) |
| Date/time, money, collections | `java.util.Date`; money as `double` (catalog, cart) and `float` (order total, line prices), no rounding; raw `Vector`/`Hashtable` | `java.time` with injected `Clock`, `BigDecimal` with per-currency scale, generic collections, records; currency shown with JDK locale formatting, tests assert amount + currency code | Replaces | Decided ([ADR-0017](adr/0017-money-bigdecimal-per-currency-scale.md), [ADR-0001](adr/0001-platform-and-dependency-baseline.md)) |
| Testing | None | JUnit 5, AssertJ, Mockito, Spring Boot Test, Modulith tests; Playwright (`e2e` profile); contract tests tagged parity/deviation + slice, `contract.pending` gate | New | Decided ([ADR-0022](adr/0022-test-strategy.md)) |
| Quality / CI | None | GitHub Actions (minimal), JaCoCo, Spotless, Gitleaks | New | Decided ([ADR-0021](adr/0021-coding-standard.md), [ADR-0023](adr/0023-ci-scope.md)); CodeQL, Dependabot, SonarCloud Out of scope (follow-up) |
| Stretch: document database | — | MongoDB + Spring Data MongoDB, Testcontainers, on a spike branch only | Spike on branch `spike/mongodb` (catalog, account data, order-ID counter, event registry; no order history; no H2 on the `mongo` profile) | Optional ([ADR-0024](adr/0024-mongodb-branch-spike.md)) |

---

## 2. Legacy technologies

### Java 2 Platform, Standard Edition 1.4
- **What it is:** the Java language and runtime of the early 2000s: no generics, enums, annotations, autoboxing,
  lambdas, records, or `java.time`.
- **How Pet Store uses it:** all code. The documented platform is J2SE 1.4.1 (`legacy/petstore1.3.1_02/docs/installing.html`).
  Raw collections (`Vector`, `Hashtable`, `Enumeration`), hand-written value objects, and `java.util.Date`. Some code
  uses `enum` as a variable name, so it does not compile on Java 5+ (AUD-72).
- **Replaced by:** Java 21. The code is rewritten in modern idioms, not upgraded in place
  ([ADR-0001](adr/0001-platform-and-dependency-baseline.md)).

### J2EE 1.3 platform and application server
- **What it is:** Java 2 Enterprise Edition 1.3 (2001): a specification for application servers that host EJBs,
  servlets/JSP, JMS, JNDI, and container-managed transactions and security.
- **How Pet Store uses it:** the application is packaged as an EAR and deployed to the J2EE 1.3 reference
  implementation server (or a compatible server) that provides all platform services.
- **Replaced by:** Spring Boot running as a plain JAR with an embedded web server. No application server.
  The standard APIs that still exist (Servlet, persistence, validation) continue under the **Jakarta EE**
  name (`jakarta.*`), and Spring Boot uses several of them.

### Apache Ant
- **What it is:** an XML-scripted build tool. Each project defines its own targets, with no standard layout and no
  dependency management.
- **How Pet Store uses it:** `build.xml` files per component compile code, run SQL setup, and package the JARs, WARs,
  and EAR.
- **Replaced by:** Maven: a standard project layout, declared dependencies downloaded from Maven Central, and a
  standard lifecycle (`compile`, `test`, `verify`, `package`) that CI can run.

### EAR / WAR / EJB-JAR packaging and deployment descriptors
- **What it is:** J2EE archive formats plus XML descriptors that tell the server how to wire everything:
  `application.xml` (EAR), `web.xml` (web module), `ejb-jar.xml` (EJBs, transactions, relationships), and
  vendor-specific files (e.g. for the reference implementation).
- **How Pet Store uses it:** all components, JNDI names, transaction attributes, CMP mappings, security, and servlet
  filters are declared in these files.
- **Replaced by:** one executable JAR. Wiring comes from annotations and Spring auto-configuration; settings come
  from `application.yml`. The descriptors are still valuable **evidence** during discovery (they document
  transactions, relationships, and protected URLs).

### Web Application Framework (WAF), Servlets, and filters
- **What it is:** Pet Store's own MVC framework built on servlets. A front-controller servlet maps request URLs to
  action classes (`mappings.xml`), then forwards to a screen.
- **How Pet Store uses it:** every page request flows through WAF: URL → action (e.g. add to cart) → event to the
  EJB tier → next screen. Servlet filters handle sign-on and character encoding.
- **Replaced by:** Spring MVC controllers inside each module, mapped to the exact legacy paths with
  `@GetMapping`/`@PostMapping` ([ADR-0003](adr/0003-ui-thymeleaf-legacy-urls-bundles.md)). Filters become Spring
  Security's filter chain and Spring Boot's forced UTF-8 encoding ([ADR-0018](adr/0018-locale-selection-and-catalog-gaps.md)).

### JSP, custom tags, and screen templates
- **What it is:** JavaServer Pages render HTML on the server. WAF's templating composes each screen from shared
  parts (header, sidebar, body) defined in `screendefinitions*.xml`.
- **How Pet Store uses it:** all UI: category and product lists, item detail, cart, sign-in, account forms,
  checkout, and order confirmation.
- **Replaced by:** Thymeleaf templates with layout fragments, which play the same role and keep the same screens.

### Enterprise JavaBeans 2.0 — session beans
- **What it is:** server-managed components. *Stateless* session beans hold business operations; *stateful*
  session beans keep per-user state between calls. Accessed via home/local interfaces looked up in JNDI.
- **How Pet Store uses it:** a stateful **ShoppingCartEJB** holds the cart. The stateful **ShoppingControllerEJB**
  (WAF state machine) and **ShoppingClientFacadeEJB** coordinate customer, cart, and order operations. Stateless beans:
  `CatalogEJB`, `SignOnEJB`, `UniqueIdGeneratorEJB`, `AsyncSenderEJB`. See `docs/discovery/petstore-webapp.md`.
- **Replaced by:** Spring `@Service` beans. Cart state moves to a serializable session-scoped bean ([ADR-0020](adr/0020-cart-behavior.md)).

### Enterprise JavaBeans 2.0 — CMP entity beans and container-managed relationships
- **What it is:** server-managed persistent objects. The container generates the SQL; relationships between entities
  are declared in `ejb-jar.xml`.
- **How Pet Store uses it:** customer data (account, profile, contact info, address, credit card), sign-on users,
  and the ID counter. The purchase-order and line-item entity beans exist in the `purchaseorder` component but are
  deployed by OPC, not by petstore; petstore uses only their value classes.
- **Replaced by:** JPA entities (implemented by Hibernate) and Spring Data repositories. The six one-to-one customer
  CMP beans become one `customer` table with embeddables (`design-spec.md` DC-9,
  [ADR-0005](adr/0005-persistence-h2-jpa-flyway.md)).

### DAO pattern with JDBC
- **What it is:** plain classes that run hand-written SQL through JDBC, often with a factory to pick
  database-specific SQL.
- **How Pet Store uses it:** catalog reads (categories, products, items, keyword search), chosen over entity beans
  for performance.
- **Replaced by:** Spring Data repository queries ([ADR-0005](adr/0005-persistence-h2-jpa-flyway.md)). The legacy
  SQL in `CatalogDAOSQL.xml` is the specification for search and ordering behavior, which the contract tests assert.

### Cloudscape database
- **What it is:** a small embedded relational database written in Java, bundled with the J2EE SDK (later became
  Apache Derby).
- **How Pet Store uses it:** holds the catalog tables (`category`, `product`, `item` and their locale-keyed
  `*_details` tables), the customer and sign-on CMP tables, and the ID counter table. Petstore has **no inventory or
  order tables**. `PopulateServlet` creates and seeds the catalog over HTTP and loads demo users and customers
  (5 categories, 16 products, 28 items, 3 locales, 4 demo users); the RI creates CMP tables on deploy.
  Oracle SQL variants ship but are unused.
- **Replaced by:** H2 (also embedded and Java-based), with the schema and seed data ported to Flyway migrations.
  The seed data is the main source for the catalog contract tests.

### JNDI and the ServiceLocator pattern
- **What it is:** Java Naming and Directory Interface: a registry the server uses to publish EJBs, data sources,
  and JMS queues. ServiceLocator caches those lookups.
- **How Pet Store uses it:** every component finds its dependencies through JNDI lookups.
- **Replaced by:** nothing directly. Spring's dependency injection passes dependencies in through constructors,
  so lookup code disappears.

### Container-managed transactions
- **What it is:** the EJB container starts and commits transactions according to attributes in `ejb-jar.xml`.
- **How Pet Store uses it:** order creation and customer updates run inside container transactions.
- **Replaced by:** Spring `@Transactional` on service methods, one transaction per user action, none around rendering
  ([ADR-0005](adr/0005-persistence-h2-jpa-flyway.md)).

### Unique ID generator
- **What it is:** a Pet Store component (`UniqueIdGeneratorEJB` + `CounterEJB` CMP) that issues IDs from a
  per-prefix counter row in `CounterEJBTable`.
- **How Pet Store uses it:** order numbers only: prefix `"1001"` + counter, giving `10011`, `10012`, ...
  The counter is unlocked read-modify-write, and its table is dropped on undeploy (AUD-34).
- **Replaced by:** a Flyway-managed database sequence starting at 1; the ID string stays `"1001"` + the sequence value
  (ADR-0006). Tests reset the sequence per class, so the first order is `10011`.

### Java Message Service (JMS) and AsyncSender
- **What it is:** the J2EE messaging API: the application puts a message on a queue and a separate consumer processes it.
- **How Pet Store uses it:** after checkout, `AsyncSenderEJB` sends the PurchaseOrder 1.1 XML as a JMS
  `TextMessage` to `jms/opc/OrderQueue` for the separate Order Processing Center (OPC) application. This message is
  petstore's **only record of the order**: petstore does not persist orders (AUD-32). Send failures can be swallowed
  while the user is shown success (AUD-29).
- **Replaced by:** a Spring Modulith application event (`OrderPlaced`) published in the order transaction. The event
  publication registry stores events in the database until listeners complete, giving reliable delivery without a
  broker. OPC itself is out of scope, so a stub OPC adapter turns the event into PurchaseOrder 1.1 XML and records it.
  Decided in ADR-0007, which also records the rejected alternatives (embedded Artemis JMS; externalizing to
  Kafka/RabbitMQ, possible later when a real consumer exists).

### XML documents and DTDs (`xmldocuments`)
- **What it is:** XML message formats with DTD schemas, processed with JAXP/DOM.
- **How Pet Store uses it:** the purchase-order document sent to OPC. Its DTD (PurchaseOrder 1.1) lives in the
  `purchaseorder` component; `xmldocuments` provides serialization helpers. Petstore does not parse or validate
  the document.
- **Replaced by:** a Java record payload for the event inside the app. At the OPC edge the event is serialized to
  PurchaseOrder 1.1 XML, which remains the external contract: the contract test validates it against the legacy DTD.
  XML processing is hardened against external entities (ADR-0007).

### SignOn component
- **What it is:** Pet Store's own authentication: a servlet filter guards protected screens (configured in
  `signon-config.xml`) and checks credentials stored in `UserEJB` through `SignOnEJB`. A second sign-on path
  exists through customer creation (AUD-2).
- **How Pet Store uses it:** sign-in, sign-out, new-user creation, and protecting account and checkout pages.
- **Replaced by:** Spring Security form login on the legacy URLs, with users from the database and BCrypt password
  hashing. Protected URLs are the legacy four plus `order.do` and `update_customer.screen`
  ([ADR-0009](adr/0009-authentication-and-sign-up.md) to [ADR-0012](adr/0012-password-hashing-and-registration-rules.md)).
  This is **in scope** because the legacy app has it.

### Internationalization
- **What it is:** per-locale screens and locale-specific catalog content. There are **no resource bundles**.
- **How Pet Store uses it:** three locales: en_US (default), ja_JP, zh_CN. Each has its own
  `screendefinitions_<locale>.xml` and its own copy of 21 JSPs (`/`, `/ja/`, `/zh/`). Catalog text and prices are
  stored per locale in `*_details` tables, each in its own currency. See AUD-62 to AUD-65.
- **Replaced by:** one Thymeleaf template set with `MessageSource` bundles for all three locales (en_US, ja_JP,
  zh_CN), text extracted from each locale's JSPs, plus the locale-keyed catalog data with per-locale prices
  (ADR-0003, ADR-0017, ADR-0018).

---

## 3. Modern technologies

### Java 21
- **Role:** language and runtime (the brief requires it).
- **Used for:** records for value objects and event payloads, sealed types and pattern matching where they simplify
  logic, `java.time` for dates, `BigDecimal` for money, generic collections and streams.

### Maven and the Maven Wrapper
- **Role:** build, dependency management, and test lifecycle.
- **Used for:** `./mvnw verify` runs compile, unit tests, integration tests, coverage, and format checks in one
  command, locally and in CI. The wrapper pins the Maven version so no install is needed.

### Spring Boot (latest stable)
- **Role:** the application framework (the brief requires Spring Boot or Quarkus).
- **Used for:** dependency injection, auto-configuration, embedded Tomcat, `application.yml` configuration with
  profiles (`dev`, `test`, `prod`), and an executable JAR started with `./mvnw spring-boot:run`. `dev` and `test` use
  H2; `prod` takes its datasource from environment variables.
  Version: the newest **3.5.x** patch, pinned when the `app/` skeleton is created (ADR-0001 addendum). The 3.5 line
  is past open-source support; upgrading to Boot 4.x is follow-up OOS-16.

### Spring Modulith
- **Role:** structures one application as independent modules that mirror the legacy vertical slices.
- **Used for:** modules `catalog`, `customer`, `signon`, `cart`, `order`, plus a small `shared` module (ADR-0002). `ModularityTests` fails the build if a module
  reaches into another's internals. `@ApplicationModuleTest` tests a module on its own. The event publication
  registry (`spring-modulith-starter-jpa`) stores `OrderPlaced` until its listener completes, replacing JMS
  ([ADR-0007](adr/0007-order-handoff-modulith-event.md)); the listener runs asynchronously after commit. Version
  line 1.4.x, matching Boot 3.5. Module documentation (`spring-modulith-docs`) is not used; it is on the test
  classpath only because `spring-modulith-starter-test` brings it. Annotation processing is off in the build, so the
  Modulith Javadoc processor does not run ([ADR-0021](adr/0021-coding-standard.md) addendum).

### Spring MVC and Thymeleaf
- **Role:** web layer and server-rendered UI.
- **Used for:** controllers per slice that keep the legacy screens and flows; Thymeleaf templates replace JSPs.
  Thin REST endpoints under `/api/v1` (JSON via Jackson, included in the web starter) expose the same operations, with
  the same session authentication and CSRF rules ([ADR-0004](adr/0004-rest-api.md)).

### Spring Security
- **Role:** authentication and access control.
- **Used for:** form login on the legacy URLs (`signon.screen`, `j_signon_check`), session-ID rotation, sign-out,
  BCrypt password hashing, CSRF tokens, and protecting the legacy pages plus `order.do` and
  `update_customer.screen` (ADR-0009 to ADR-0012).

### Spring Data JPA, Hibernate, H2, and Flyway
- **Role:** relational persistence.
- **Used for:** JPA entities and repositories per module; H2 as the local embedded database (nothing to install);
  Flyway migrations for the schema, and seed data ported from `Populate-UTF8.xml` (the legacy app loaded it over HTTP
  through `PopulateServlet`, AUD-60) into a dev/test-only location, so every run starts from the same known data
  ([ADR-0005](adr/0005-persistence-h2-jpa-flyway.md)).

### Jakarta Bean Validation
- **Role:** declarative input validation.
- **Used for:** sign-up, account and checkout forms. The required-field sets come from the legacy code; the per-field
  card checks and the unified option lists are deviations ([ADR-0016](adr/0016-server-side-form-validation.md)).

### Testing stack
- **JUnit 5:** test framework; random test order is used to prove tests are independent.
- **Maven Surefire / Failsafe:** run unit and integration tests. Both write `@DisplayName` values into the JUnit XML
  (`JUnit5Xml30StatelessReporter`, `usePhrasedTestCaseMethodName=true`) for the equivalence report. _Decided,
  ADR-0022 addendum._
- **AssertJ, Mockito:** readable assertions; mocks for unit tests.
- **Spring Boot Test + MockMvc:** contract and acceptance tests against controllers and full flows.
- **Spring Modulith test support:** module-level tests, `Scenario` for published events, and Awaitility (brought in
  by the Modulith test starter) to wait for the asynchronous hand-off.
- **Playwright for Java:** a few browser journeys in the `e2e` Maven profile (`./mvnw verify -Pe2e`). _Decided, ADR-0022._
- **Testcontainers:** a real MongoDB in Docker, on the MongoDB spike branch only _(optional, ADR-0024)_.
- **PIT mutation testing:** shows the tests catch deliberate bugs. _Optional, not scheduled (ADR-0023)._

### Quality and CI
- **GitHub Actions:** minimal CI: `./mvnw verify` and `./mvnw verify -Pe2e` on JDK 21 for every push and pull request
  (ADR-0023). The equivalence report is generated locally for now.
- **JaCoCo:** coverage gate of 80% line and 70% branch (ADR-0022).
- **Spotless + google-java-format:** enforces Google Java Style; `javac -Xlint:all -Werror` (ADR-0021).
- **Dependabot:** automated dependency-update pull requests. _Out of scope (follow-up), ADR-0023._
- **CodeQL:** GitHub's static security analysis. _Out of scope (follow-up), ADR-0023._
- **SonarCloud:** code-quality dashboard; needs a token stored as a GitHub secret. _Out of scope (follow-up), ADR-0023._
- **Gitleaks:** scans for committed secrets in CI (Decided, ADR-0023).

### MongoDB and Spring Data MongoDB _(optional stretch goal: branch spike, ADR-0024)_
- **Role:** a time-boxed spike on a separate branch, after the relational slices. The main build never depends on
  MongoDB or Docker.
- **Used for:** on branch `spike/mongodb`: the catalog (per-locale details embedded), then the account data
  (`signonUsers`, `customers`) and the order-ID counter (`counters`) (ADR-0024 addendum 2026-12-07). The Spring
  Modulith event registry is in MongoDB too (`spring-modulith-starter-mongodb`, Modulith BOM; ADR-0024 addendum
  "H2-free `mongo` profile"), so on `mongo` H2, JPA and Flyway do not start. No order-history collection (owner decision 2026-12-06, ADR-0024 addendum); the app does not persist orders (AUD-32). There is no
  inventory collection: petstore has no inventory (AUD-36). Module repository interfaces are the swap point.
- **How:** `spring-boot-starter-data-mongodb` (Boot BOM) with `MongoTemplate`; auto-configuration excluded outside
  the `mongo` profile. Tests: `spring-boot-testcontainers` + `org.testcontainers:mongodb` (image `mongo:8.0`), run
  by `./mvnw verify -Pmongo` only. Seed: `db/mongo/catalog-seed.json`, generated from V10_1 by
  `scripts/make_mongo_seed.py`; demo accounts from `db/seed/demo-accounts.yml`.
- **Transactions:** on `mongo` the only manager is Spring Data MongoDB's `MongoTransactionManager`; sign-up (FR-39)
  reaches it through the `accountTransactionManager` alias and checkout through `transactionManager`; MongoDB must be a replica
  set (Testcontainers' is; the README `docker run` uses `--replSet rs0`). _Optional, ADR-0024 addendum 2026-12-07._

---

## 4. Migration tooling (how the work is done, not part of the app)

| Tool | Role in this project |
|---|---|
| Claude Code (VS Code extension) | Runs discovery, writes docs and code, under the rules in `CLAUDE.md` |
| Claude Opus / Sonnet | Opus for discovery, design, and reviews; Sonnet for implementation |
| `.claude/settings.json` | Enforced deny rules (legacy read-only, no pushes, no secret files) and the test-lock hook |
| `.claude/hooks/guard-tests.sh` | Blocks edits to approved contract tests unless the human unlocks them |
| `.claude/agents/reviewer.md` | Read-only reviewer subagent (Sonnet) with a fixed migration checklist |
| `scripts/equivalence_matrix.py` | Builds the functional-equivalence table from real JUnit results: parity vs deviation counts, ADR-prefix check, pending slices. Tested with Python's standard `unittest` (`python3 -m unittest discover -s scripts -v`; fixtures in `scripts/testdata/`) |
| `scripts/extract_bundles.py` + `scripts/bundles/map.txt` | Generates the message bundles, the FR-19 legacy text tables and the empty-key allow-list from the legacy JSPs and screen definitions (T-BUNDLES, ADR-0003 addendum). `--check` compares without writing; it refuses to change the locked contract tables while the tests are locked |
| `scripts/make_placeholder_images.py` (Python + Pillow) | Writes the app's final placeholder images (42 GIFs plus the `fish1.jpg` JPEG): flat tile, category color, subject text, a "Generated placeholder" label. Pillow is a script-only tool in a local venv (README), not an app dependency. _Decided, ADR-0025 addendum "placeholders are final"._ |
| `scripts/check_image_prompts.py` | Checks that `docs/image-prompts.md` lists exactly the 42 legacy image paths with their GIF header sizes, and keeps the additions (`images/fish1.jpg`) apart; `--with-additions` checks the app's images folder (T-IMG-PROMPTS, ADR-0025); tested with `unittest` |
| `scripts/repeat-verify.sh` | Proves determinism: repeated runs in random order must match |
| `docs/legacy-manifest.sha256` + `scripts/check-legacy.sh` | Proves `legacy/` is unchanged (legacy code is local only, not in Git, because of its license) |
| Git history | Approved contract-suite commit, one commit per phase/task |

---

## 5. Legacy technologies not migrated (out of scope)

| Legacy technology | Where it's used | Why out of scope | Follow-up |
|---|---|---|---|
| Message-driven beans | OPC and supplier applications | Brief covers the petstore app only | Migrate OPC as its own service consuming `OrderPlaced` |
| JavaMail | Mailer component (order e-mails), used by OPC; not bundled in the petstore EAR | Part of order processing, not petstore | Spring Mail behind an event listener |
| Swing / Java Web Start admin client | Admin application | Not part of petstore | Web admin UI if needed |
| Supplier web services / XML exchange | Supplier application | Not part of petstore | Re-evaluate with OPC |
