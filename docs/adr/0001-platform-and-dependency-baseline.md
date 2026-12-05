# ADR-0001: Platform and dependency baseline

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-67, AUD-69, AUD-70, AUD-71, AUD-72, AUD-73, AUD-75

## Context
The legacy app runs on the J2EE SDK 1.3.1 RI, J2SE 1.4.1 and Cloudscape. It depends on JNDI, 10 CMP 2.x entities,
stateful and stateless session beans, CMT and JMS 1.0.2 (AUD-67). Its libraries are end-of-life: `base64.jar`,
JSTL 1.0, Ant 1.3 and others (AUD-75). Some code does not compile on Java 5 or later (`enum` used as an identifier)
and uses raw types, `Vector`/`Hashtable`/`Date` (AUD-72). A static `ServiceLocator` holds mutable state (AUD-73).
Dead and phantom wiring exists (AUD-69, AUD-70), and several bundled classes are used only by OPC, supplier or admin
(AUD-71). Sources: `docs/discovery/audit.md`, `docs/discovery/inventory.md` §1–2.

The brief requires Java 21 and Spring Boot (latest stable), built with Maven and runnable with no app server.

## Options considered
1. **Newest Spring Boot GA, pinned when the `app/` skeleton is created (chosen).** Spring Modulith, Hibernate,
   Flyway and the rest come from Boot's dependency management.
2. Newest patch of the previous Spring Boot major. More library compatibility, shorter support window.

## Decision
- Java 21 (no preview features). Maven with the Maven Wrapper.
- Spring Boot: the newest GA release on the day the skeleton is created. The exact Boot, Spring Modulith and
  managed-library versions are recorded in `plan-of-record.md` in the scaffold entry and in an addendum to this ADR.
- Only dependencies named in `design-spec.md` (and in the ADRs it builds on) are added.
- The code is rewritten, not ported: records, typed collections, `java.time`, constructor injection, no static
  mutable state, no JNDI or ServiceLocator (AUD-72, AUD-73).
- Not ported: the dead or phantom wiring in AUD-69 and AUD-70.
- **Follow-up:** the OPC/supplier/admin-only classes in AUD-71 leave scope with OPC. Petstore keeps only the
  PurchaseOrder 1.1 value model and its DTD (see ADR-0007).

## Consequences
- No app server, EAR, descriptors or JNDI. Runtime wiring is checked at compile time and at context start.
- Version choice is deferred to scaffold day; it must be written down then, so the build stays reproducible.
- Contract tests: none directly. These findings have no user-visible behavior.

## Addendum (2026-12-05): Spring Boot 3.5.x pinned
Raised by the Phase 3 design review (finding 6). The newest Boot GA is 4.x, which splits auto-configuration into
per-technology starters and moves to Jackson 3 and Spring Modulith 2.x, so the dependency list in `design-spec.md`
§12 would not match it. Options offered: (1) newest Boot 4.x GA with a capability-based dependency list; (2) **the
last Spring Boot 3.5.x patch (chosen by the owner)**. The owner confirmed this choice after being told that Boot 3.5
is, to Claude's knowledge, past its open-source support end (about June 2026).
- Spring Boot: the newest **3.5.x** patch on scaffold day, with the Spring Modulith 1.4.x line that matches it.
  The exact versions are recorded in the scaffold entry of `plan-of-record.md`.
- This supersedes "the newest GA release on the day the skeleton is created" in the Decision above.
- **Known risk:** no free security patches for the 3.5 line. **Follow-up:** upgrade to Boot 4.x (OOS-16 in
  `requirements.md`).

## Addendum (2026-12-05): versions pinned at scaffold (T-SCAFFOLD)
Recorded as the Decision and the first addendum require. These are the newest releases on scaffold day within the
lines the first addendum allows.
- Spring Boot **3.5.16** (parent). Managed versions in use: Spring Framework 6.2.19, Spring Security 6.5.11,
  Hibernate ORM 6.6.53.Final, Flyway **11.7.2**, H2 2.3.232, Thymeleaf 3.1.5, Tomcat 10.1.55, Jackson 2.21.4,
  JUnit Jupiter 5.12.2.
- Spring Modulith **1.4.14** (BOM).
- Flyway: `flyway-core` alone supports H2 at 11.7.2 (the test contexts migrate an H2 database with it), so **no
  separate Flyway H2 module** is added.
- Not managed by Boot, pinned in `app/pom.xml`: Maven 3.10.2 (wrapper 3.3.4), spotless-maven-plugin 3.12.0 with
  google-java-format 2.0.0, jacoco-maven-plugin 0.8.16, Playwright 1.65.2 (`e2e` profile).
- Bytecode targets Java 21 (`java.version=21`). The build was verified on JDK 21.0.13 and on JDK 25.0.3 (the
  `.sdkmanrc` default).
