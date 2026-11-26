# Adopting a Java project

What detection looks for in a Java project built with Maven, how to
choose a base when the packages match none, and how to add the
architecture test. Package layouts and rules are in
[java/layouts.md](java/layouts.md); versions in
[java/versions.md](java/versions.md).

`<skill>` below is this skill's folder. Commands run from the project
root.

## Requirements

- A JDK of the version in `pom.xml`. If detection reported a Java or
  Spring Boot version the catalog does not support, the skill has
  already stopped.
- The build runs with the project's own Maven Wrapper (`./mvnw -B
  verify`), or with `mvn -B verify` if it has none. Do not add a wrapper
  during adoption.

## What detection reads

`horreo_detect.py` reads `pom.xml`, the sources under `src/main/java`
(file names and `package` lines, and a few annotations) and the
resources. It never runs the build.

**Project and stack.** `name` is the `artifactId`, `group` the
`groupId` (or the parent's), and the base package is the package of the
one class annotated with `@SpringBootApplication`. The Java version
comes from `java.version` (or `maven.compiler.release`); Spring Boot
from the `spring-boot-starter-parent` version.

**Base**, from the packages under the base package:

| Base | Recognised by |
|---|---|
| `modular-monolith` | A `spring-modulith-*` dependency. Each direct sub-package other than `shared` is a module, and its own base is recognised inside it |
| `hexagonal`, `ports-and-adapters` | `domain` and `application.port.in` |
| `hexagonal`, `clean` | `entity` and `usecase.boundary.in` |
| `hexagonal`, `onion` | `core.domain` and `core.application.api` |
| `vertical-slice` | `features` |
| `layered` | `service`, plus `repository`, `model` or `controller` |

**Add-ons**, from the pieces each horreo add-on leaves behind:

| Add-on | Recorded when | Reported as partial when |
|---|---|---|
| `cqrs` | Command and query sub-packages of the inbound ports (hexagonal) or of `service` (layered), or `…CommandHandler` / `…QueryHandler` classes in features | — |
| `persistence` | `spring-boot-starter-flyway`, the `postgresql` driver and `src/main/resources/db/migration` | JPA or JDBC without one of those (H2, no migrations, another database) |
| `rest-api` | `openapi-generator-maven-plugin` and `openapi.yaml` or `openapi/*.yaml` | Controllers without a contract (code-first) |
| `messaging-publisher` | A `KafkaMessageSender` or `RabbitMessageSender`; `outbox` is true with `Outbox` and `OutboxRelay` | `KafkaTemplate` or `RabbitTemplate` used directly |
| `messaging-consumer` | An `Inbox` class and `@KafkaListener` or `@RabbitListener` methods | Listeners without an inbox |
| `projections` | A `projection` package of the inbound ports (hexagonal) or of `service` (layered), or `…Projector` classes in features | — |
| `scheduled-jobs` | `shedlock-spring` and a `@Scheduled` method other than the outbox relay's, or ShedLock without a publisher | `@Scheduled` without a lock |
| `auth` | `spring-boot-starter-security-oauth2-resource-server` | Spring Security set up another way |
| `observability` | `spring-boot-starter-opentelemetry` | Actuator alone |

Options not visible in the code take the catalog default.

**Partial means not recorded.** A partial capability works in the
project but not in the shape the other skills expect. Recording it would
make them build on pieces that are not there. Tell the user what
applying the add-on would mean for it, for example: "`add-persistence`
would add Flyway and PostgreSQL with Testcontainers; the H2 setup stays
until you remove it."

## When the packages match no base

Code organised by technical role at the top (`web`, `product`,
`service`) or by feature without a `features` package matches no base.
Show the user the top-level packages and what each base would expect,
then recommend the closest:

| The code is organised by | Closest base | It would expect |
|---|---|---|
| Layer: controllers, services and repositories in separate packages | `layered` | `controller`, `service`, `repository`, `model`, `dto`, `config`, `exception` |
| Business concept, each with its own controller, service and repository | `vertical-slice` | `features.<use case>` and `shared.<concept>` |
| Domain model kept apart from frameworks | `hexagonal` | `domain`, `application.port.in`, `application.port.out`, `application.usecase`, `infrastructure.…` |

Record the base the user chooses. The packages are not moved: the next
step is `verify-architecture`, which lists every package that is not
where the base expects it.

## Adding the architecture test

Only when the project has no `ArchitectureTest` (or `ModularityTest` in a
modular monolith). Show the user the changes below before making them.

1. ArchUnit, if `pom.xml` does not have it: the property and the test
   dependency, with the version from
   [java/versions.md](java/versions.md):

   ```xml
   <properties>
     <archunit.version>1.5.1</archunit.version>
   </properties>
   ```

   ```xml
   <dependency>
     <groupId>com.tngtech.archunit</groupId>
     <artifactId>archunit-junit5</artifactId>
     <version>${archunit.version}</version>
     <scope>test</scope>
   </dependency>
   ```

2. Render the test of the base, with the manifest just written:

   ```bash
   python3 <skill>/scripts/render.py <skill>/assets/java/architecture/<base> . --manifest horreo.toml
   ```

   For `hexagonal`, add
   `--vars-file <skill>/assets/java/hexagonal-namings.toml:<naming>`.

3. For a `modular-monolith`:
   - render `assets/java/architecture/modular-monolith` as above; it
     writes `ModularityTest`, which refers to a class named
     `Application`. If the `@SpringBootApplication` class has another
     name, change that reference in the rendered file;
   - add `spring-modulith-starter-test` with `test` scope if it is
     missing (its version comes from the Spring Modulith BOM the project
     already imports);
   - for each module, render the test of the module's base with the
     module package:

     ```bash
     python3 <skill>/scripts/render.py <skill>/assets/java/architecture/<module base> . --manifest horreo.toml \
       --var basePackage=<base package>.<module>
     ```

     plus the `--vars-file` option for a `hexagonal` module.

4. Build:

   ```bash
   ./mvnw -B verify
   ```

   A failing `ArchitectureTest` lists each class that breaks a rule. Do
   not change the rule; follow step 3 of the skill.

The rules use `allowEmptyShould(true)`: on packages that do not exist
yet they pass, so a layered test on code that has no `service` package
passes without checking anything. The packages that hold the code are
then reported by `verify-architecture` as outside the base.

Add-ons may also bring rules (`cqrs`, `scheduled-jobs`, the messaging
add-ons). They are not added during adoption; the summary names the
add-ons whose rules are missing so the user can compare with each
add-on's reference.

## Without Python

Detect by hand with the two tables in *What detection reads*: read
`pom.xml`, list the packages (`find src/main/java -name '*.java'`), and
search for the classes and annotations named there. Write the manifest
following [manifest.md](manifest.md), check it as its *Without Python*
section says, and copy the architecture test template of the base into
`src/test/java/<base package path>/`, replacing `{{basePackage}}` with
the base package (or the module package) and, for `hexagonal`, the other
placeholders with the values of the naming's table in
`assets/java/hexagonal-namings.toml`.
