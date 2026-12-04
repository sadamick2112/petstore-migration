# Technology Guide — Legacy and Modern Pet Store

This guide explains every technology in the legacy Java Pet Store 1.3.1_02 and in the migrated application,
how each one is used in this project, and which modern technology replaces which legacy one.

**Status legend** (keep these current as ADRs are accepted):
- **Decided** — accepted in an ADR (link it).
- **Proposed** — planned, but must be confirmed in the Phase 2 interview and recorded as an ADR.
- **Optional** — attempt only if time allows.
- **Out of scope** — listed for completeness; a follow-up item.

> Legacy details were verified against `legacy/` in Phase 1 discovery (2026-12-04). See `docs/discovery/`
> (`inventory.md`, the per-component docs, and `audit.md`). Discovery findings override this guide.

---

## 1. Replacement map at a glance

| Concern | Legacy (J2EE 1.3, ~2002) | Modern (Java 21, Spring Boot) | Relationship | Status |
|---|---|---|---|---|
| Language / runtime | J2SE 1.4.1 (documented platform; `build.xml` sets no source/target) | Java 21 (LTS) | Replaces | Decided (brief) |
| Build | Apache Ant (`build.xml`) | Apache Maven + Maven Wrapper | Replaces | Proposed |
| Packaging / runtime host | EAR deployed to J2EE 1.3 application server | Executable Spring Boot JAR, embedded Tomcat | Replaces | Decided (brief) |
| Application framework | J2EE platform services (EJB container, JNDI, descriptors) | Spring Boot (dependency injection, auto-configuration) | Replaces | Decided (brief) |
| Modular structure | Separate components (catalog, customer, cart, …) packaged as EJB/web modules | Spring Modulith modules with enforced boundaries | Replaces | Proposed |
| Web request handling | Servlets + WAF front controller (`mappings.xml`) | Spring MVC controllers | Replaces | Proposed |
| Views | JSP + custom tags + WAF screen templates (`screendefinitions*.xml`) | Thymeleaf templates + layout fragments | Replaces | Proposed |
| HTTP API for tests | None (HTML only) | REST endpoints (Spring MVC + Jackson JSON) | New | Proposed |
| Business logic | Session beans (stateless and stateful) | Spring `@Service` beans | Replaces | Proposed |
| Shopping cart state | Stateful session bean | Session-scoped Spring bean / HTTP session | Replaces | Proposed |
| Persistence (entities) | EJB 2.0 CMP entity beans with container-managed relationships | JPA entities (Hibernate) + Spring Data repositories | Replaces (JPA is CMP's successor) | Proposed |
| Persistence (catalog reads) | DAO classes using raw JDBC and per-database SQL | Spring Data JPA queries (or `JdbcClient` where simpler) | Replaces | Proposed |
| Database | Cloudscape (embedded Java DB bundled with the J2EE SDK), RMI XA datasource `jdbc/petstore/PetStoreDB` | H2 in-memory/file database | Replaces | Proposed |
| Schema and seed data | Catalog tables: `PopulateServlet` (`/Populate`, HTTP) from `PopulateSQL.xml` + `Populate-UTF8.xml`; CMP tables: created by the RI on deploy | Flyway versioned migrations | Replaces | Proposed |
| Transactions | Container-managed transactions (descriptor attributes) | Spring `@Transactional` | Replaces | Proposed |
| Service lookup | JNDI + ServiceLocator pattern | Constructor dependency injection | Removed (no longer needed) | Proposed |
| ID generation | UniqueIdGenerator / Counter entity bean | Database sequence via JPA | Replaces | Proposed |
| Async order hand-off | JMS queue send (AsyncSender) to the Order Processing Center | Spring Modulith application events + event publication registry | Replaces | Proposed |
| Message format | XML documents validated by DTDs (`xmldocuments`) | Java record event payload (JSON if externalized) | Replaces | Proposed |
| Authentication | Custom SignOn component: `SignOnFilter` + `SignOnEJB`/`UserEJB` + `signon-config.xml` (4 protected URLs) | Spring Security form login | Replaces | Proposed |
| Password storage | Plaintext, compared with `String.equals` (AUD-13) | BCrypt hashes | Replaces (improvement) | Proposed |
| Validation | Hand-written checks in web actions and EJBs | Jakarta Bean Validation (`@NotBlank`, `@Email`, …) | Replaces | Proposed |
| Internationalization | No resource bundles: per-locale screen definitions and JSP copies for en_US, ja_JP, zh_CN, plus locale-keyed catalog rows with per-locale prices | Spring `MessageSource` + locale-specific data | Replaces | Proposed |
| Configuration | Deployment descriptors (`web.xml`, `ejb-jar.xml`, `application.xml`, vendor XML) | Annotations + `application.yml` with profiles | Replaces | Proposed |
| Date/time, money, collections | `java.util.Date`; money as `double` (catalog, cart) and `float` (order total, line prices), no rounding; raw `Vector`/`Hashtable` | `java.time`, `BigDecimal`, generic collections, records | Replaces | Proposed |
| Testing | None | JUnit 5, AssertJ, Mockito, Spring Boot Test, Modulith tests | New | Decided |
| Quality / CI | None | GitHub Actions, JaCoCo, Spotless, Dependabot, CodeQL | New | Proposed |
| Stretch: document database | — | MongoDB + Spring Data MongoDB, Testcontainers | Replaces H2 under a profile | Optional |

---

## 2. Legacy technologies

### Java 2 Platform, Standard Edition 1.4
- **What it is:** the Java language and runtime of the early 2000s: no generics, enums, annotations, autoboxing,
  lambdas, records, or `java.time`.
- **How Pet Store uses it:** all code. The documented platform is J2SE 1.4.1 (`legacy/petstore1.3.1_02/docs/installing.html`).
  Raw collections (`Vector`, `Hashtable`, `Enumeration`), hand-written value objects, and `java.util.Date`. Some code
  uses `enum` as a variable name, so it does not compile on Java 5+ (AUD-72).
- **Replaced by:** Java 21. The code is *translated* to modern idioms, not upgraded in place (see the ADR on
  re-platforming directly to Java 21).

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
- **Replaced by:** Spring MVC controllers (one per slice) with `@GetMapping`/`@PostMapping`. Filters become Spring
  Security's filter chain and Spring Boot's default encoding.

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
- **Replaced by:** Spring `@Service` beans. Cart state moves to a session-scoped bean (or HTTP session attribute).

### Enterprise JavaBeans 2.0 — CMP entity beans and container-managed relationships
- **What it is:** server-managed persistent objects. The container generates the SQL; relationships between entities
  are declared in `ejb-jar.xml`.
- **How Pet Store uses it:** customer data (account, profile, contact info, address, credit card), sign-on users,
  and the ID counter. The purchase-order and line-item entity beans exist in the `purchaseorder` component but are
  deployed by OPC, not by petstore; petstore uses only their value classes.
- **Replaced by:** JPA entities (implemented by Hibernate) with `@OneToMany`/`@OneToOne` relationships and Spring Data
  repositories. JPA was designed as CMP's successor, so the mapping is direct.

### DAO pattern with JDBC
- **What it is:** plain classes that run hand-written SQL through JDBC, often with a factory to pick
  database-specific SQL.
- **How Pet Store uses it:** catalog reads (categories, products, items, keyword search), chosen over entity beans
  for performance.
- **Replaced by:** Spring Data repository queries. The legacy SQL is the specification for search and ordering
  behavior, which the contract tests assert.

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
- **Replaced by:** Spring `@Transactional` on service methods, with the same boundaries as the legacy attributes.

### Unique ID generator
- **What it is:** a Pet Store component (`UniqueIdGeneratorEJB` + `CounterEJB` CMP) that issues IDs from a
  per-prefix counter row in `CounterEJBTable`.
- **How Pet Store uses it:** order numbers only: prefix `"1001"` + counter, giving `10011`, `10012`, ...
  The counter is unlocked read-modify-write, and its table is dropped on undeploy (AUD-34).
- **Replaced by:** a database sequence via JPA, started at a value chosen in the design so IDs are deterministic in tests.

### Java Message Service (JMS) and AsyncSender
- **What it is:** the J2EE messaging API: the application puts a message on a queue and a separate consumer processes it.
- **How Pet Store uses it:** after checkout, `AsyncSenderEJB` sends the PurchaseOrder 1.1 XML as a JMS
  `TextMessage` to `jms/opc/OrderQueue` for the separate Order Processing Center (OPC) application. This message is
  petstore's **only record of the order**: petstore does not persist orders (AUD-32). Send failures can be swallowed
  while the user is shown success (AUD-29).
- **Replaced by:** a Spring Modulith application event (`OrderPlaced`) published in the order transaction. The event
  publication registry stores events in the database until listeners complete, giving reliable delivery without a
  broker. OPC itself is out of scope, so a stub listener records the event.
  *Alternative (record in the ADR):* Jakarta Messaging with an embedded ActiveMQ Artemis broker, closest to the legacy
  semantics; or externalize events to Kafka/RabbitMQ when a real consumer exists.

### XML documents and DTDs (`xmldocuments`)
- **What it is:** XML message formats with DTD schemas, processed with JAXP/DOM.
- **How Pet Store uses it:** the purchase-order document sent to OPC. Its DTD (PurchaseOrder 1.1) lives in the
  `purchaseorder` component; `xmldocuments` provides serialization helpers. Petstore does not parse or validate
  the document.
- **Replaced by:** a Java record payload for the event. The DTD remains the specification: the event must carry
  every field it requires, which the message contract test checks.

### SignOn component
- **What it is:** Pet Store's own authentication: a servlet filter guards protected screens (configured in
  `signon-config.xml`) and checks credentials stored in `UserEJB` through `SignOnEJB`. A second sign-on path
  exists through customer creation (AUD-2).
- **How Pet Store uses it:** sign-in, sign-out, new-user creation, and protecting account and checkout pages.
- **Replaced by:** Spring Security form login with users from the database and BCrypt password hashing. Protected
  URLs mirror the legacy configuration. This is **in scope** because the legacy app has it.

### Internationalization
- **What it is:** per-locale screens and locale-specific catalog content. There are **no resource bundles**.
- **How Pet Store uses it:** three locales: en_US (default), ja_JP, zh_CN. Each has its own
  `screendefinitions_<locale>.xml` and its own copy of 21 JSPs (`/`, `/ja/`, `/zh/`). Catalog text and prices are
  stored per locale in `*_details` tables, each in its own currency. See AUD-62 to AUD-65.
- **Replaced by:** Spring `MessageSource` and locale-specific data. Which locales are migrated is an
  interview decision (ADR).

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
  profiles (`default` = H2, `mongo` = MongoDB), and an executable JAR started with `./mvnw spring-boot:run`.

### Spring Modulith
- **Role:** structures one application as independent modules that mirror the legacy vertical slices.
- **Used for:** modules `catalog`, `customer`, `signon`, `cart`, `order`. `ModularityTests` fails the build if a module
  reaches into another's internals. `@ApplicationModuleTest` tests a module on its own. The event publication
  registry provides reliable events (replaces JMS). It can also generate module documentation diagrams.

### Spring MVC and Thymeleaf
- **Role:** web layer and server-rendered UI.
- **Used for:** controllers per slice that keep the legacy screens and flows; Thymeleaf templates replace JSPs.
  Thin REST endpoints (JSON via Jackson) expose the same operations as stable contracts for tests.

### Spring Security
- **Role:** authentication and access control.
- **Used for:** form login, sign-out, BCrypt password hashing, and protecting the same pages the legacy sign-on
  protected.

### Spring Data JPA, Hibernate, H2, and Flyway
- **Role:** relational persistence.
- **Used for:** JPA entities and repositories per module; H2 as the local embedded database (nothing to install);
  Flyway migrations for the schema and the seed data ported from the legacy SQL scripts, so every run starts from
  the same known data.

### Jakarta Bean Validation
- **Role:** declarative input validation.
- **Used for:** account, address, and checkout forms, with rules taken from the legacy validation code.

### Testing stack
- **JUnit 5:** test framework; random test order is used to prove tests are independent.
- **AssertJ, Mockito:** readable assertions; mocks for unit tests.
- **Spring Boot Test + MockMvc:** contract and acceptance tests against controllers and full flows.
- **Spring Modulith test support:** module-level tests and verification that events are published.
- **Testcontainers:** a real MongoDB in Docker for the stretch-goal tests _(optional)_.
- **PIT mutation testing:** shows the tests catch deliberate bugs _(optional)_.

### Quality and CI
- **GitHub Actions:** runs `./mvnw verify` on JDK 21 for every push and pull request, plus the equivalence-matrix script.
- **JaCoCo:** line and branch coverage report, with a minimum threshold.
- **Spotless (+ the chosen formatter):** enforces the chosen coding standard; CI fails on unformatted code.
- **Dependabot:** automated dependency-update pull requests.
- **CodeQL:** GitHub's static security analysis.
- **SonarCloud** _(optional)_: code-quality dashboard; needs a token stored as a GitHub secret.
- **Gitleaks** _(optional)_: scans for committed secrets.

### MongoDB and Spring Data MongoDB _(optional stretch goal)_
- **Role:** replaces the relational database when the `mongo` profile is active.
- **Used for:** document models (catalog, customer with embedded profile and addresses, orders with embedded line
  items, inventory as its own collection for atomic stock updates), indexes for category lookups, keyword search
  (text index), and order history. Repository interfaces stay the same, so only the persistence adapters change.
  Details: the MongoDB section of `design-spec.md`.

---

## 4. Migration tooling (how the work is done, not part of the app)

| Tool | Role in this project |
|---|---|
| Claude Code (VS Code extension) | Runs discovery, writes docs and code, under the rules in `CLAUDE.md` |
| Claude Opus / Sonnet | Opus for discovery, design, and reviews; Sonnet for implementation |
| `.claude/settings.json` | Enforced deny rules (legacy read-only, no pushes, no secret files) and the test-lock hook |
| `.claude/hooks/guard-tests.sh` | Blocks edits to approved contract tests unless the human unlocks them |
| `.claude/agents/reviewer.md` | Read-only Opus reviewer with a fixed migration checklist |
| `scripts/equivalence_matrix.py` | Builds the functional-equivalence table from real JUnit results |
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
