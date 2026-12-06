# ADR-0022: Test strategy

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** AUD-76; CLAUDE.md (Test integrity, Determinism rules); `scripts/equivalence_matrix.py`

## Context
The legacy app has no tests (AUD-76). CLAUDE.md defines two kinds of tests: locked **contract** tests derived from
legacy behavior and traced to FR IDs (in `app/src/test/java/com/example/petstore/contract/**` and
`app/src/test/resources/contract/**`), and **unit** tests written test-first in each slice. Many decisions in these
ADRs intentionally change legacy behavior; the equivalence report must tell parity apart from deviation.

## Options considered
Parity/deviation tagging:
1. **JUnit `@Tag("parity")` / `@Tag("deviation")`, with the ADR in the deviation's display name (chosen).**
2. Custom `@Parity` / `@Deviation(adr = …)` annotations meta-annotated with `@Tag`. Adds a test-support library.
3. A display-name convention only. Cannot filter test runs by tag.

Test layers:
1. MockMvc + Spring Modulith test support only, no browser.
2. **The same plus browser end-to-end journeys (chosen),** with Playwright for Java (chosen over HtmlUnit and
   Selenium), in a separate Maven profile (chosen over always running in `verify`).

Database state per test class:
1. **Flyway clean + migrate before each class (chosen).**
2. A fresh in-memory H2 database per class. A new Spring context per class (slower).
3. Roll back each test. Sequences and event-registry writes do not roll back.

Coverage gate:
1. **80% line / 70% branch (chosen).**
2. 90% line / 80% branch.
3. Report only.

## Decision
**Tagging (parity vs deviation)**
- Every contract test has exactly one of `@Tag("parity")` or `@Tag("deviation")`.
- A **parity** test asserts behavior that matches legacy. Display name: `[FR-03] adds an item to the cart`.
- A **deviation** test asserts an intentional difference approved in an ADR. Its display name carries the FR and the
  ADR: `[FR-05][ADR-0010] order.do requires sign-on`. Its requirement row in `requirements.md` uses the level
  `Contract (deviation: ADR-0010)`.
- `scripts/equivalence_matrix.py` reads the FR ID, the tag and any ADR ID, and reports parity and deviation
  separately. A deviation test without an ADR ID, or a test with neither or both tags, fails the report.
- Maven can run either group (`-Dgroups=parity`).
- Unit tests (outside `contract`) are not tagged parity or deviation.

**Layers**
- Contract and acceptance tests: `@SpringBootTest` + MockMvc against the HTML screens and the REST API (ADR-0004), on
  H2, under the `test` profile.
- Events: Spring Modulith `Scenario` / `PublishedEvents` for `OrderPlaced`. Order XML: validated against the legacy
  PurchaseOrder 1.1 DTD, copied as a contract test resource (ADR-0007).
- Module tests: `@ApplicationModuleTest` per module, plus `ModularityTests`.
- Unit tests: JUnit 5, AssertJ, Mockito, test-first, next to the code.
- Browser journeys: Playwright for Java against the app on a random port, in a Maven profile `e2e`
  (`./mvnw verify -Pe2e`). They are few, contract-tagged journeys (browse → cart → sign on → checkout, sign-up,
  locale switch). `./mvnw verify` without the profile stays browser-free.

**Determinism**
- A JUnit extension runs Flyway `clean` + `migrate` (schema and seed) before each contract and integration class, so
  every class starts from the seed and the order-ID sequence restarts (first order `10011`). `clean` is enabled only
  in the `test` profile.
- A fixed `Clock` and zone, a fixed locale. The correlation-ID supplier (ADR-0015) and the AES-GCM nonce source
  (ADR-0013) are replaced with fixed-value test beans, shared by the contract tests through a test configuration in
  the `contract` package. Methods run in random order
  (`junit.jupiter.testmethod.order.default=random`) to prove independence.

**Coverage**
- JaCoCo fails `verify` below 80% line and 70% branch coverage of production code.

## Consequences
- The equivalence report can show "N parity, M deviation (each with its ADR)" from real test results.
- Contract tests are written only in the approved test-authoring step and are then locked (CLAUDE.md).
- Playwright downloads a browser on first use. That cost stays out of the default `verify`; CI runs both (ADR-0023).
- `equivalence_matrix.py` needs a change to read tags and ADR IDs. That is a tooling task, done before the contract
  suite is written.

## Addendum (2026-12-05): FR vs NFR rows, and pending slices
**FR vs NFR.** A "Fix in migration" finding whose result a test can observe through HTTP, JSON or the order hand-off
becomes an FR row at `Contract (deviation: ADR-nnnn)`. A fix with no observable behavior (for example BCrypt storage,
secrets from the environment, dead code not ported) becomes an NFR row that cites the AUD and ADR and names its proof
(unit, module or architecture test, or design review). NFR rows are not in the equivalence matrix. Chosen by the owner
over "every fix as an FR deviation" and "FR at Design review".

**Pending slices.** The contract suite is written and locked before the slices (PLAYBOOK Phase 5), yet every task must
end with `./mvnw verify` green and no test may be disabled. Options offered: (1) **slice tags plus a pending list
(chosen)**; (2) write contract tests per slice; (3) accept a red build until the end.
- Each contract test class carries one slice tag: `shared`, `catalog`, `signon`, `customer`, `cart`, `order` (in
  addition to `parity`/`deviation`).
- The pom property `contract.pending` lists the slice tags not yet implemented; Surefire/Failsafe exclude them.
  Scaffold starts with all six.
- Each slice task removes its own tag. From then on its contract tests run in every `verify`.
- CI and the evidence task fail if `contract.pending` is not empty. The contract tests themselves are never edited.

**Tags are not in the JUnit XML.** A unit meta-test (outside `contract`) scans the contract classes and fails if a test
has neither or both of `parity`/`deviation`, has no slice tag, or if `deviation` and an `[ADR-nnnn]` display-name
prefix do not go together.

## Addendum (2026-12-05): tagging rules after the Phase 3 design review
- **Latest slice.** A contract test's slice tag is the **latest** slice, in build order, that the test needs. Build
  order is `shared` → `catalog` → `cart` → `signon` → `customer` → `order` (owner decision: cart moved before
  sign-on). The FR → slice map lives in `design-spec.md` §13 and is the only source for it.
- **Shrink only.** `contract.pending` only ever loses tags. Adding one back is a "never assume" stop. The reviewer
  checks the pom diff on every slice task.
- **REST names.** A REST test for a parity FR is `[FR-nn][ADR-0004] …`. For a deviation FR it carries the row's ADR
  first, then ADR-0004: `[FR-07][ADR-0019][ADR-0004] …`. Both are tagged `deviation`.
- **E2E.** Browser journeys live in package `contract.e2e` and run only in the `e2e` Maven profile (Failsafe
  include). They also carry slice and parity/deviation tags like any contract test.
- **Coverage gate timing.** The scaffold configures JaCoCo with enforcement off (there is no production logic yet).
  T-SHARED turns it on, and from then it stays on.
- **Failure seams.** Contract tests may replace the beans listed in `design-spec.md` §13 with Mockito spies to
  inject infrastructure failures. No other production bean is mocked in a contract test.

## Addendum (2026-12-05): fixed random-order seed; constructor injection in tests
Raised by the T-SCAFFOLD review.
- **Seed.** Methods still run in random order, but with a fixed seed
  (`junit.jupiter.execution.order.random.seed=20260115` in `app/src/test/resources/junit-platform.properties`), so an
  order-dependent failure can be reproduced (CLAUDE.md: no unseeded randomness). To explore other orders, change the
  seed in a local run.
- **Constructor injection.** The owner decided that "constructor injection only" (CLAUDE.md) covers tests too. Test
  classes take beans through their constructor. `spring.test.constructor.autowire.mode=all` is set in
  `junit-platform.properties`, so the constructor needs no `@Autowired`. This applies to the contract support in
  T-CT-BASE as well. CLAUDE.md was updated to say so.

## Addendum (2026-12-05): display names in the JUnit XML; partly pending FRs
Raised in T-TOOLING. Owner decisions.
- **Display names in the XML.** By default Surefire writes the method name, not the `@DisplayName`, into the JUnit
  XML, so the report could not see `[FR-nn][ADR-nnnn]`. Surefire and Failsafe now use their built-in
  `JUnit5Xml30StatelessReporter` with `usePhrasedTestCaseMethodName=true`. No new dependency. This was chosen over
  repeating the FR and ADR tokens in method names.
- **Partly pending FRs.** An FR whose mapped slices are all in `contract.pending` is reported "Pending" (not a gap).
  An FR with only some slices pending is judged on the tests that ran, with a note naming the pending slices. If no
  test ran, it is a gap. This was chosen over keeping it "Pending" until all its slices are done.
- **ADR prefix check.** The report fails a deviation row unless each of its tests carries the row's ADR first,
  optionally followed by `[ADR-0004]`. A parity row's tests may carry `[ADR-0004]` alone or no ADR.

## Addendum (2026-12-05): parameterized and factory tests in the JUnit XML
Raised by the Phase 4 review (finding S5); probed in T-CT-BASE step 1.
- **Probe.** A throwaway class (deleted after the run) with a plain `@Test`, three `@ParameterizedTest`s (default
  `name`, own `name=`, `{displayName}`) and two `@TestFactory`s (flat, and with a nested `DynamicContainer`) ran
  through Surefire with `JUnit5Xml30StatelessReporter` and `usePhrasedTestCaseMethodName=true`.
- **Result.** Each invocation's XML name is the method's `@DisplayName` followed by the invocation name, e.g.
  `[FR-91] parameterized, default name[1] s=a` and `[FR-94] factory container dynamic one`. So a parameterized test
  or a flat factory always starts with the method's `[FR-nn]…` prefix, which the tag meta-test already requires;
  `name=` needs no prefix. The exception: a test inside a `DynamicContainer` gets the **container's** name first
  (`[FR-95] inner container [FR-95] factory with nested container[FR-95] leaf`), so a container without the prefix
  would drop its tests out of the equivalence report.
- **Decision.** No `name=` rule. Instead the tag meta-test (`ContractTagRules`, rule `FLAT_FACTORY`) requires a
  contract test factory to declare only `DynamicTest` elements (`Stream`, `Collection`, `Iterable`, `Iterator`
  or array of `DynamicTest`, or one `DynamicTest`); `DynamicNode` and `DynamicContainer` fail. Tests:
  `ContractFactoryRuleTests`.

## Addendum (2026-12-05): compiling the browser journeys
Raised in T-CT-ORDER. Playwright is a dependency of the `e2e` profile only (design-spec §12), but the default build
compiled `contract.e2e`, so a journey importing Playwright would break `./mvnw verify`. Options offered: (1)
**compile `contract.e2e` only in the `e2e` profile (chosen, owner)**; (2) defer the journeys. The default build has
a `maven-compiler-plugin` `testExclude` for `**/contract/e2e/**`; the `e2e` profile overrides it to nothing. The
tag meta-test checks the journeys whenever they are compiled (`-Pe2e`).
