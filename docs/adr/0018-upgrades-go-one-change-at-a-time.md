# 0018. Upgrades change one thing at a time, with recipes, on the JDK of each step

Status: accepted

## Context

`upgrade-java-spring-boot` brings a project from Java 8 and Spring Boot
1.x or 2.x to the stack the other skills generate (Java 25 and Spring
Boot 4.2). The distance is large: the servlet and persistence APIs moved
from `javax` to `jakarta`, JUnit 4 gave way to JUnit 5, configuration
properties were renamed, starters were split, and test slices moved
packages.

The project is usually working code with tests and a history. The user
needs to be able to review each change, and to know which step broke a
test when one breaks. Two facts constrain the order:

- Spring Boot 1.5 needs Java 8, Spring Boot 3 needs Java 17, and Spring
  Boot 4 is what horreo pins on Java 25. No single JDK builds the project
  at both ends.
- OpenRewrite publishes recipes for each Spring Boot line up to 4.0 and
  for each Java version. A recipe does most of a step, never all of it.

## Decision

**A fixed path of small steps**, each changing Spring Boot or Java, never
both: Boot 2.7 on Java 8, Java 17, Boot 3.5, Java 25, Boot 4.0, Boot 4.2.
A project starts at the step that matches its versions. The path and the
versions of each step are in `shared/references/java/versions.md`.

**Each step is a recipe, then manual fixes, then a green build, then one
commit.** The recipe runs from the command line
(`rewrite-maven-plugin:run`), so the plugin never enters the
`pom.xml`. The fixes the recipes are known to leave are listed per step
in the skill's reference. A step is finished only when the build passes
and the number of tests run is not lower than before the step: a test
that a migration silently dropped is a failure.

**Each step builds on a JDK it supports**, in a container
(`eclipse-temurin` images) when the machine does not have that JDK, so
the user installs nothing.

**The skill works without a manifest.** A project that needs it is not a
horreo project yet; the last step names `adopt-project`.

## Consequences

- The history of the upgrade reads as one commit per step, each with a
  green build, which is what a reviewer and `git bisect` need.
- The project's own behaviour is preserved, including what horreo would
  not generate (H2, code-first controllers). Converging on horreo's
  add-ons is a separate decision, made through `adopt-project`.
- Step 4.0 to 4.2 has no recipe; the reference lists what changes by
  hand. A future recipe can replace that list.
- The verified path is the one the evaluation project exercised: Spring
  Boot 1.5 with web, JPA, validation, Actuator and JUnit 4. Other
  libraries (Spring Security, Spring Cloud, Kafka) have recipes of their
  own that are named but not exercised.

## Alternatives considered

- **One recipe from 1.5 to 4.0** (`UpgradeSpringBoot_4_0` includes the
  earlier ones). Fewer commands, but one huge diff, no green build in
  between and no way to tell which change broke a test.
- **Change Java and Spring Boot together** at each line. Saves steps, but
  a failure could come from either change.
- **Rewrite by hand from a list of changes.** Works everywhere, but is
  slow and misses the mechanical changes recipes do reliably, such as
  renaming imports across a large codebase.
