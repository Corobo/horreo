# Upgrading Java and Spring Boot projects

How to run each step of the upgrade on a Maven project. The versions, the
recipes and the JDK of each step are in
[java/versions.md](java/versions.md), section *Upgrade path*; this file
says how to run them and what they leave to fix.

**Built:** the whole path on a Spring Boot 1.5.22 project on Java 8 with
the web, JPA (H2), validation and Actuator starters and JUnit 4 tests,
through every step to Spring Boot 4.2.0 on Java 25, with the same six
tests green after each step, three times: once while writing this
reference, once by an agent following only this skill, and once from a
copy without the Maven Wrapper, added with the command in section 1, and
with every step built from clean. The same project importing
`spring-boot-dependencies` instead of using the parent, with the versions
of its Maven plugins pinned in its `pom.xml`, went through every step
once, with the same six tests green. The fixes they needed are the Boot 2
ones on Spring Data, Actuator and the tests; without the parent, the
plugin of the Java 25 step was also given its version, which it builds
without, with a warning. The other fixes listed are known changes of each
line that they did not exercise.

**Not built yet:** Spring Security, Spring Cloud, Kafka or RabbitMQ,
Spring Batch, a project that starts on Java 11, a parent POM of the
company's own, and multi-module builds.
Their recipes are part of the same OpenRewrite modules, but no project
has been taken through them; read the diff of those parts with extra
care. Nor has a Java 8 project that sets `maven.compiler.release` been
taken through the whole path: if its compiler plugin reads the property,
the baseline fails on JDK 8 with `invalid flag: --release`.

## 1. Inventory

Read from `pom.xml`:

- the parent `spring-boot-starter-parent` and its version (a project
  without that parent imports `spring-boot-dependencies`; the recipes
  handle both),
- `java.version` (or `maven.compiler.release` / `source`),
- the dependencies that are not managed by Spring Boot, with their
  versions: they may need their own upgrade at some step (Lombok,
  MapStruct, springdoc or springfox, Testcontainers before 1.x, Spring
  Cloud).

Count what the steps will touch:

```bash
grep -rlE "import javax\.(persistence|validation|servlet|annotation|transaction)" src | wc -l
```

```bash
grep -rl "import org.junit.Test;" src/test | wc -l
```

The project needs the Maven Wrapper (`mvnw`) so that every step builds
with the same Maven on any JDK. If it has none and the baseline can be
run here, add it before the baseline, with Maven installed locally:

```bash
mvn -N org.apache.maven.plugins:maven-wrapper-plugin:3.3.4:wrapper \
  -Dtype=only-script -Dmaven=3.10.3
```

Maven 3.10.3 runs on Java 8 and later, so the same wrapper serves every
step. If Maven is not installed either, ask the user to add the wrapper.

Do not commit it yet. Once the baseline passes and the plan is confirmed,
it is the first commit of the upgrade branch, on its own, before the
first step. Commit message: `build: add the Maven Wrapper`.

If the skill stops before that commit, remove what the command added:
`mvnw`, `mvnw.cmd` and `.mvn/wrapper/`, and `.mvn/` too if that leaves it
empty. The `target/` folder of the baseline stays: it is build output,
which Git lists only when the project does not ignore it.

**Baseline build.** Build on the JDK of the project's current Java
version (section 2) and note the summary line that Surefire prints at the
end:

```
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
```

The number of tests run, minus the skipped ones, is the baseline. If the
project has integration tests run by Failsafe, add its summary too.

## 2. Building on the JDK of a step

Each step names a JDK. Use a local one if it is installed (on macOS
`/usr/libexec/java_home -V` lists them; elsewhere look at `JAVA_HOME` and
the package manager), with `JAVA_HOME` set for the command:

```bash
JAVA_HOME=/path/to/jdk-17 ./mvnw -B clean verify
```

Otherwise build in a container with that JDK, mounting the project and
the local Maven repository. The command runs as the current user, so the
files Maven writes stay owned by them. That user has no home directory in
the image, so Java's `user.home` must be set too; without it Maven
creates a folder named `?` inside the project and downloads everything
there:

```bash
JDK_IMAGE="eclipse-temurin:17.0.21_9-jdk-noble"
docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp -e MAVEN_OPTS=-Duser.home=/tmp \
  -v "$PWD":/project -v "$HOME/.m2":/tmp/.m2 -w /project \
  "$JDK_IMAGE" ./mvnw -B clean verify
```

The recipe commands of section 3 run the same way, with the recipe
command in place of `./mvnw -B clean verify`.

Always build with `clean`, the baseline too: when only the `pom.xml`
changes, Maven may not compile again, and the step would pass on the
classes the previous JDK compiled.

| Java of the step | Image |
|---|---|
| 8 | `"eclipse-temurin:8u512-b09-jdk-noble"` |
| 17 | `"eclipse-temurin:17.0.21_9-jdk-noble"` |
| 25 | A local JDK 25, the one that builds horreo projects. No image is pinned for it |

No image is pinned for any other version either: name the JDK and say
so, never a tag from memory.

A project whose tests start containers (Testcontainers) needs the Docker
socket inside that container. Prefer a local JDK for those steps, or ask
the user.

## 3. Running a recipe

The plugin runs from the command line; nothing is added to the
`pom.xml`. Spring Boot recipes:

```bash
./mvnw -B org.openrewrite.maven:rewrite-maven-plugin:6.46.1:run \
  -Drewrite.recipeArtifactCoordinates=org.openrewrite.recipe:rewrite-spring:6.37.1 \
  -Drewrite.activeRecipes=<recipe> \
  -Drewrite.exportDatatables=false
```

Java recipes use
`org.openrewrite.recipe:rewrite-migrate-java:3.42.1` instead. The plugin
runs on Java 8 and later, so it uses the same JDK, local or in a
container, as the build of the step. It ends with `BUILD SUCCESS` and a
list of the files it changed; it does not build the project.

Then read the whole diff (`git diff`) before building. Recipes make
mechanical changes well and miss what needs a decision; the lists below
say what to expect. A simple project may need none of the listed fixes
at a step.

To find renamed or removed configuration properties at a Spring Boot
step, when the project has configuration the recipe did not change (it
is optional; the recipes rename the common properties), add
`spring-boot-properties-migrator` with `runtime` scope, start
the application or run the tests, read the report it logs, fix the
properties and **remove the dependency** before committing.

## 4. The steps

Start at the first step whose *From* matches the project. A Spring Boot
2.0 to 2.6 project starts at **Boot 2** too: its recipe includes every
2.x line. Spring Boot 1.x before 1.5 is not covered by the recipes;
bring it to 1.5 by hand first.

A Spring Boot recipe sets the parent to the newest patch of its line that
it finds, which can be later than the one in the *Upgrade path* table.
Before building, set the parent (or the imported
`spring-boot-dependencies`) to the version of the table: it is the one
this path was verified with. In a project without the parent, set
`spring-boot-maven-plugin` to that version too, unless both read the same
property; keep the versions of the other plugins that the recipe raises.

### Boot 2: Spring Boot 1.5 to 2.7, on JDK 8

Recipe: `org.openrewrite.java.spring.boot2.UpgradeSpringBoot_2_7`.

It changes the parent to 2.7, adds `spring-boot-starter-validation`
(no longer part of the web starter), renames `server.context-path` and
other properties, replaces `WebMvcConfigurerAdapter` with
`WebMvcConfigurer`, rewrites `@RequestMapping(method = …)` to
`@GetMapping` and the like, and migrates the tests from JUnit 4 to
JUnit 5 (`@RunWith(SpringRunner.class)` removed, `@Before` to
`@BeforeEach`, `@Test(expected = …)` to `assertThrows`).

It also makes small changes nobody asked for: it removes `@Autowired`
from single constructors, replaces Hibernate Validator's `@NotBlank` and
`@NotEmpty` with the `javax.validation` ones, and leaves blank lines in
the test imports. They are harmless; mention them in the review.

The baseline build of a 1.5 project may log `repo.spring.io … 401`
warnings from old POMs that still name that repository. They are
harmless and disappear with the parent upgrade.

Fix by hand:

- Spring Data 2: `findOne(id)` became `findById(id)`, which returns an
  `Optional`; `save(Iterable)` became `saveAll`; `delete(id)` became
  `deleteById`. The compiler finds them all.
- Actuator 2: endpoints moved under `/actuator` (`/health` is
  `/actuator/health`) and only `health` is exposed over HTTP by default.
  `management.security.*` no longer exists: the recipe comments it out;
  delete the comment. If the project exposed other endpoints (in 1.5,
  `management.security.enabled=false` opened all of them), this is a
  behaviour change: ask the user whether to expose them again with
  `management.endpoints.web.exposure.include`, secured with Spring
  Security if they were secured before, and report the answer.
- Tests that called the old endpoint paths.
- Spring Security 5, if present: the recipe keeps
  `WebSecurityConfigurerAdapter`, deprecated but working until Boot 3.

Commit message: `build: upgrade to Spring Boot 2.7`.

### Java 17, on JDK 17

Recipe: `org.openrewrite.java.migrate.UpgradeToJava17`.

It sets `java.version` (or `maven.compiler.release`, or
`maven.compiler.source` and `target`) to 17 and replaces APIs removed
after Java 8. In a project with the parent that sets only
`maven.compiler.release`, it also adds `java.version`; the step was built
with both.

Fix by hand:

- JAXB and other Java EE modules removed from the JDK: add
  `javax.xml.bind:jaxb-api` and an implementation if the code uses them.
- Libraries whose old versions fail on Java 17, usually annotation
  processors and bytecode tools: upgrade Lombok, MapStruct, Mockito
  agents and Jacoco to versions that support the JDK.

Commit message: `build: move to Java 17`.

### Boot 3: Spring Boot 2.7 to 3.5, on JDK 17

Recipe: `org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_5`.

It changes the parent to 3.5 and moves `javax.persistence`,
`javax.validation`, `javax.servlet` and `javax.annotation` imports to
`jakarta`. It also migrates Spring Security to 6 (no
`WebSecurityConfigurerAdapter`) and renames properties of 3.x.

Fix by hand:

- Hibernate 6 generates ids differently: a plain `@GeneratedValue` now
  uses one sequence per entity (`<table>_seq`) instead of
  `hibernate_sequence`. With a schema created by Hibernate nothing
  breaks; with a real database the migration that creates the new
  sequences, starting after the current maximum id, is part of this
  step.
- URLs no longer match with a trailing slash (`/products/` is not
  `/products`). Tests or clients that relied on it need the exact path.
- Dependencies that still use `javax`: upgrade to their Jakarta versions
  (springfox has none; springdoc-openapi 2 replaces it).

Commit message: `build: upgrade to Spring Boot 3.5`.

### Java 25, on JDK 25

Recipe: `org.openrewrite.java.migrate.UpgradeToJava25`.

It sets `java.version` (or `maven.compiler.release`, or
`maven.compiler.source` and `target`) to 25 and configures Mockito as a
Java agent in Surefire
(`maven-dependency-plugin` `properties` goal plus
`-javaagent:${org.mockito:mockito-core:jar}`), because the JDK no longer
lets Mockito attach itself. It does so even when no test uses Mockito;
`spring-boot-starter-test` brings Mockito anyway, so keep it.

Fix by hand:

- In a project without the parent, the `maven-dependency-plugin` the
  recipe adds has no version: Maven warns and takes the newest one.
  Give it the one Spring Boot manages, `maven-dependency-plugin.version`
  in the POM of the imported `spring-boot-dependencies`, under
  `~/.m2/repository/org/springframework/boot/spring-boot-dependencies/`.
- Annotation processors and bytecode tools again, to versions that
  support Java 25.

Commit message: `build: move to Java 25`.

### Boot 4: Spring Boot 3.5 to 4.0, on JDK 25

Recipe: `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0`.

It changes the parent to 4.0 and applies the modular starters:
`spring-boot-starter-web` becomes `spring-boot-starter-webmvc`, test
support comes from one test starter per technology
(`spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`)
and the test slice annotations move packages
(`org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`,
`org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest`).

Check by hand, when the project uses them:

- Jackson 3: `com.fasterxml.jackson.databind` becomes
  `tools.jackson.databind`, and `ObjectMapper` becomes `JsonMapper` in
  Spring's configuration. Without the web starter, add
  `spring-boot-starter-jackson`.
- Starters renamed in 4: the resource server is
  `spring-boot-starter-security-oauth2-resource-server`, and RabbitMQ is
  `spring-boot-starter-rabbitmq` (`spring-boot-starter-amqp` now means
  AMQP 1.0).
- Testcontainers 2: modules are `testcontainers-postgresql`,
  `testcontainers-kafka` and so on, with classes in
  `org.testcontainers.postgresql` and the like.

Commit message: `build: upgrade to Spring Boot 4.0`.

### Boot 4.2: Spring Boot 4.0 to 4.2, on JDK 25

There is no recipe yet. Change the version of the parent to 4.2.0 by
hand, or the one of the imported `spring-boot-dependencies` and of
`spring-boot-maven-plugin`, and build with deprecation warnings shown:

```bash
./mvnw -B clean verify -Dmaven.compiler.showDeprecation=true
```

Replace what the build reports as deprecated in 4.2 when the
replacement is named in the warning; otherwise list it in the summary.

Commit message: `build: upgrade to Spring Boot 4.2`.

## 5. Checking a step

A step is green when:

- `./mvnw -B clean verify` passes on the step's JDK,
- the Surefire summary reports at least the baseline number of tests run
  and not more skipped ones,
- `git diff --stat` and `git status --short` show only what the recipe
  and the fixes changed: no build output or downloaded files.

Then commit everything the step changed, and nothing else.

Runtime warnings that appear along the way (for example
`spring.jpa.open-in-view is enabled by default`, logged from Spring Boot
2.0 on) are reported in the summary, not silenced: changing them changes
behaviour.

## Without Python

This skill uses no scripts.
