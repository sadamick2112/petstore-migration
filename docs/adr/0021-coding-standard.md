# ADR-0021: Coding standard

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** CLAUDE.md (Engineering rules); AUD-72

## Context
CLAUDE.md names Google Java Style, enforced by Spotless with google-java-format. The legacy code has no standard and
no static checks.

## Options considered
Formatter:
1. **Google Java Style through Spotless and google-java-format (chosen).**
2. Palantir Java Format (4-space indent, 120 columns). Would need a CLAUDE.md change.
3. Spring Java Format (tabs). Would also need a CLAUDE.md change.

Further static checks:
1. **Only the compiler: `-Xlint:all -Werror` (chosen).**
2. Add Error Prone. More bug checks; a compiler plugin and occasional JDK-upgrade friction.
3. Add Checkstyle with the Google config. Overlaps with the formatter.

## Decision
- Spotless with google-java-format. `spotless:check` is bound to `verify`, so unformatted code fails the build.
  `./mvnw spotless:apply` before finishing a task.
- `javac` runs with `-Xlint:all -Werror`. A warning that cannot be fixed is suppressed at the narrowest scope, with a
  comment explaining why.
- No Error Prone or Checkstyle.

## Consequences
- Formatting is never a review topic. CI fails on drift (ADR-0023).
- Security analysis is not covered by these checks. CodeQL is a follow-up (ADR-0023).

## Addendum (2026-12-05): annotation processing off
Raised by the T-SCAFFOLD review. `spring-modulith-starter-core` puts two annotation processors on the compile
classpath (`spring-modulith-apt`, `spring-boot-configuration-processor`). No annotation claims them, so javac emits a
`processing` lint warning, and `-Werror` fails the build. Their output (Javadoc metadata for `spring-modulith-docs`,
configuration metadata for IDEs) is not used (design-spec §12).
- `maven-compiler-plugin` runs with `<proc>none</proc>`. No lint category is suppressed: `-Xlint:all -Werror` stays
  as decided. This is a build-wide switch, not a narrow-scope suppression, because the warning comes from the build
  classpath, not from code.
- A later task that needs an annotation processor (none is planned) must turn processing back on for that processor
  only (`<annotationProcessorPaths>`), with a "never assume" stop first.
