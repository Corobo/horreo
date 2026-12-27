# Scaffolding a Java project

Stack: Java, Spring Boot and Maven with the wrapper. Exact versions are in
[java/versions.md](java/versions.md); the templates already pin them.
Versions the user chose go in the rendered files (section 4).
Package layouts and architecture rules are in
[java/layouts.md](java/layouts.md).

`<skill>` below is this skill's folder. Commands run from the project root,
where `horreo.toml` already exists and validates.

## Requirements

- A JDK of the version in the manifest's `[stack].java`. Check with
  `java -version`. If it is missing or older, stop and tell the user; do
  not lower the version in the manifest to match the machine.
- No segment of `base-package` and no module name is a Java keyword
  (`case`, `package`, `import`, `default`): `validate` refuses it,
  because the project would not compile. A `case-service` gets one
  from the default base package. Propose another word to the user, such
  as the plural (`cases`), and once they accept it change the manifest
  and validate it again; the project name can stay. With a go-ahead given
  in advance, take the word you propose and name it in the summary.
- No Maven installation is needed. The wrapper downloads it on first use,
  which requires network access.

## 1. Render the common files

For a project inside a larger repository, read section 5 first: when the
project inherits from a parent POM there, it replaces this section.

```bash
python3 <skill>/scripts/render.py <skill>/assets/java/base . --manifest horreo.toml
```

| File | Purpose |
|---|---|
| `pom.xml` | Spring Boot parent, the core starter, test dependencies and ArchUnit |
| `mvnw`, `mvnw.cmd`, `.mvn/wrapper/` | Maven wrapper |
| `src/main/java/<base package>/Application.java` | Entry point |
| `src/main/resources/application.yaml` | Application name |
| `src/test/java/<base package>/ApplicationTests.java` | Checks that the application context starts |
| `.gitignore`, `README.md` | Build output exclusions and build instructions |

The `pom.xml` configures Mockito as an explicit Java agent for the tests.
Keep that configuration: without it the build prints deprecation warnings
on current JDKs.

If `README.md` or `.gitignore` already existed, the renderer skipped them.
Merge the missing lines by hand after showing them to the user.

## 2. Render the base

### `layered`

```bash
python3 <skill>/scripts/render.py <skill>/assets/java/layered . --manifest horreo.toml
```

Creates the `service`, `repository`, `model`, `config` and `exception`
packages and `ArchitectureTest`. The `controller` and `dto` packages are
created later by the `rest-api` add-on.

### `hexagonal`

Pass the manifest's naming variant as the table of the vars file:

```bash
python3 <skill>/scripts/render.py <skill>/assets/java/hexagonal . --manifest horreo.toml \
  --vars-file <skill>/assets/java/hexagonal-namings.toml:<naming>
```

`<naming>` is `[architecture].naming`, or `ports-and-adapters` when the
manifest does not set it. This creates the seven packages of the variant
(see the table in [java/layouts.md](java/layouts.md)) and `ArchitectureTest`
with the package names of that variant.

### `vertical-slice`

```bash
python3 <skill>/scripts/render.py <skill>/assets/java/vertical-slice . --manifest horreo.toml
```

Creates the `features` and `shared` packages and `ArchitectureTest`.
Feature packages are created later, one per use case, by the add-ons and
the `generate-*` skills.

### `modular-monolith`

A module is a small project of its own base, rooted at
`<base package>.<module>` (see [java/layouts.md](java/layouts.md)). The
same templates are rendered once per module.

1. Render the `shared` module and `ModularityTest`:

   ```bash
   python3 <skill>/scripts/render.py <skill>/assets/java/modular-monolith . --manifest horreo.toml
   ```

2. For **each** `[[modules]]` entry of the manifest, render the module
   package and then the templates of the module's base, both with the
   module package as `basePackage`:

   ```bash
   python3 <skill>/scripts/render.py <skill>/assets/java/module . --manifest horreo.toml \
     --var basePackage=<base package>.<module> --var moduleName=<module>
   ```

   ```bash
   python3 <skill>/scripts/render.py <skill>/assets/java/<module base> . --manifest horreo.toml \
     --var basePackage=<base package>.<module>
   ```

   For a `hexagonal` module add
   `--vars-file <skill>/assets/java/hexagonal-namings.toml:<naming>` to
   the second command, with the module's `naming` or
   `ports-and-adapters`.

   Each module gets its packages and its own `ArchitectureTest` in
   `src/test/java/<base package path>/<module>/`.

3. Add Spring Modulith to `pom.xml`; in a child of a parent POM, the
   property and the bill of materials go in the parent, with the rest of
   its diff (section 5). The version property, next to the others:

   ```xml
   <spring-modulith.version>2.2.0</spring-modulith.version>
   ```

   The bill of materials, before `<dependencies>`:

   ```xml
   <dependencyManagement>
     <dependencies>
       <dependency>
         <groupId>org.springframework.modulith</groupId>
         <artifactId>spring-modulith-bom</artifactId>
         <version>${spring-modulith.version}</version>
         <type>pom</type>
         <scope>import</scope>
       </dependency>
     </dependencies>
   </dependencyManagement>
   ```

   And two dependencies, the second one with the other test
   dependencies:

   ```xml
   <dependency>
     <groupId>org.springframework.modulith</groupId>
     <artifactId>spring-modulith-starter-core</artifactId>
   </dependency>
   ```

   ```xml
   <dependency>
     <groupId>org.springframework.modulith</groupId>
     <artifactId>spring-modulith-starter-test</artifactId>
     <scope>test</scope>
   </dependency>
   ```

4. Make bean names fully qualified in `Application.java`, so that
   components of different modules may share a class name:

   ```java
   @SpringBootApplication(nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
   public class Application {
   ```

   with
   `import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;`.

5. Remove the last paragraph of `README.md`, the one that says the
   application starts and exits. Spring Modulith has a scheduler of its
   own that keeps it running; `Ctrl+C` stops it.

`ModularityTest` verifies the boundaries between modules with Spring
Modulith; each module's `ArchitectureTest` verifies the rules of its own
base. Both pass on empty modules.

### Other bases

If the manifest's base has no section above, this skill cannot generate it
for Java yet. Say so and stop.

## 3. What the generated packages contain

Each package holds only a `package-info.java` describing what belongs there
and what it may depend on. They are documentation for whoever adds code
next, human or agent; keep them.

No sample classes are generated. Use the `generate-*` skills to add real
code.

## 4. Build

If the manifest has `[versions]`, first put the ones that apply in the
rendered files, which the renderer writes with the defaults:

| Key | Where |
|---|---|
| `spring-boot` | `<parent><version>` in `pom.xml` |
| `archunit` | `<archunit.version>` in `pom.xml` |
| `spring-modulith` | `<spring-modulith.version>` in `pom.xml` |
| `maven` | `distributionUrl` in `.mvn/wrapper/maven-wrapper.properties`, where it appears twice |

The other keys are read by the add-ons that need them. In a child of a
parent POM these properties are the parent's (section 5): what it already
has wins, and tell the user when they chose another version; what this
skill adds to it (ArchUnit, Spring Modulith) takes `[versions]` first and
then the table.

```bash
./mvnw -B verify
```

Expected: the build succeeds, `ApplicationTests` passes and every rule in
`ArchitectureTest` passes (in a `modular-monolith`, `ModularityTest` and
the `ArchitectureTest` of each module). The architecture rules pass on
empty packages and start applying as code is added.

If the wrapper cannot download Maven, the problem is network access, not
the project. Report it; do not replace the wrapper with a local Maven.

In a child of a parent POM, run the wrapper of the repository from the
project folder (section 5).

## 5. Inside a larger repository

The target is inside a git repository whose root is a folder above it.
What the project builds with depends on whether there is a parent POM.

**Find it**, before writing anything. From the nearest folder above the
target that exists up to the repository root, take the nearest `pom.xml`
with `<packaging>pom</packaging>`. It is the parent when its own chain of
`<parent>` elements reaches `spring-boot-starter-parent` with a Spring
Boot version of the same major as the one in
[java/versions.md](java/versions.md). Otherwise:

- No such `pom.xml`: generate a complete project with section 1. It has
  its own wrapper and versions, and builds alone.
- A parent that does not reach `spring-boot-starter-parent`, or another
  major of Spring Boot: say so and ask whether to generate a complete
  project instead; if not, stop. Do not change what the parent inherits
  from.
- A usable parent, but the user prefers a complete project: section 1.
  Leave the parent as it is, without the project in its `<modules>`, and
  say that a build from the root does not include it. Its own wrapper is
  intended.

Look for the wrapper too: the nearest `mvnw` in the folders above. With
none, the child gets its own, unless one of those folders has a `.mvn/`,
which a second one would hide: then stop before writing anything, and
say that the repository needs its wrapper first (`mvn wrapper:wrapper`
at the root, where a Maven installation is available).

**Render the child**, instead of section 1. `<parent …>` are the parent's
own coordinates as its `pom.xml` writes them, in single quotes when one
is an expression such as `'${revision}'` (a `groupId` or `version` it
does not declare comes from its `<parent>`), `<parent pom>` the relative path from the project folder
to the parent's `pom.xml` (`../../pom.xml` for `services/orders-service`),
and `<wrapper>` the relative path to the nearest `mvnw` above
(`../../mvnw`):

```bash
python3 <skill>/scripts/render.py <skill>/assets/java/child . --manifest horreo.toml \
  --var parentGroup=<parent groupId> --var parentArtifact=<parent artifactId> \
  --var parentVersion=<parent version> --var parentPom=<parent pom> --var wrapper=<wrapper>
```

```bash
python3 <skill>/scripts/render.py <skill>/assets/java/base/src src --manifest horreo.toml
```

The child has no version of its own, no properties and no wrapper: it
inherits them. Then render the architecture with section 2, as for any
project: without it there are no packages and no `ArchitectureTest`.

Two things depend on the repository:

- If no folder above has a `mvnw`, pass `--var wrapper=./mvnw` and give
  the project its own: render `<skill>/assets/java/base/.mvn` to `.mvn`,
  and `mvnw` and `mvnw.cmd` from the same folder. That wrapper builds the
  parent as well, run from the parent's folder.
- If `git check-ignore -q target/` fails in the project folder, the
  repository does not ignore the build output: render
  `<skill>/assets/java/base/.gitignore` to `.gitignore` too.

**Complete the parent.** Read it and prepare, as one diff, only what is
missing from this list; what it inherits from a parent POM on disk is not
missing. Keep the versions it already has, even when they
are not the ones of the table, and say which ones differ. Unless the
only change in the parent is the project's line in `<modules>`, run its
build once before changing it, to have something to compare with.

1. The project in `<modules>`, as the path from the parent's folder.
2. ArchUnit, in `<properties>` and `<dependencyManagement>`:

   ```xml
   <archunit.version>1.5.1</archunit.version>
   ```

   ```xml
   <dependency>
     <groupId>com.tngtech.archunit</groupId>
     <artifactId>archunit-junit5</artifactId>
     <version>${archunit.version}</version>
     <scope>test</scope>
   </dependency>
   ```

3. Mockito as an explicit agent, for the reason of section 1. In
   `<build><pluginManagement><plugins>`:

   ```xml
   <plugin>
     <groupId>org.apache.maven.plugins</groupId>
     <artifactId>maven-surefire-plugin</artifactId>
     <configuration>
       <!-- Mockito as an explicit agent: self-attaching is deprecated in recent JDKs. -->
       <argLine>-javaagent:${org.mockito:mockito-core:jar} -Xshare:off</argLine>
     </configuration>
   </plugin>
   ```

   and in `<build><plugins>`, not in `<pluginManagement>`, so that every
   child runs it without declaring it:

   ```xml
   <plugin>
     <!-- Exposes each dependency's path as a property, used by surefire for the Mockito agent. -->
     <groupId>org.apache.maven.plugins</groupId>
     <artifactId>maven-dependency-plugin</artifactId>
     <executions>
       <execution>
         <goals>
           <goal>properties</goal>
         </goals>
       </execution>
     </executions>
   </plugin>
   ```

   Put them in the parent only when it lists no other module. Otherwise
   put both plugins in the project's own `<build><plugins>`, and say so:
   in the parent they would change the tests of modules that already
   work. Those of a module without Mockito would not start, and one that
   measures coverage could lose it without a warning.

   For the same reason, keep an `argLine` the parent already sets. If it
   is surefire configuration, write its value followed by the agent, in
   the `pom.xml` where the agent goes. If a plugin sets it
   as a property, as JaCoCo does, write
   `@{argLine} -javaagent:${org.mockito:mockito-core:jar} -Xshare:off`;
   without such a property, `@{argLine}` makes the tests fail.
4. `<java.version>` in `<properties>`, with the manifest's
   `[stack].java`, when the parent lists no other module. If it has
   another value, or other modules and no value, do not change it: write
   the property in the project's own `<properties>`.

For a `modular-monolith`, the version property and the bill of materials
of Spring Modulith go in the parent too (*Inside a larger repository* in
[java/versions.md](java/versions.md)); the two dependencies stay in the
project.

**Build** from the project folder with `<wrapper> -B verify`, and once
from the parent's folder with
`<its wrapper> -B verify -pl <module path> -am`: both must pass, with no
new warnings. Never run `mvn install`: the child finds its parent through
`<relativePath>`.

If the parent already had other modules, what else to run depends on what
changed in it:

- **Only the project's line in `<modules>`:** `<its wrapper> -B validate`
  from the parent's folder. It reads the POM of every module, and fails
  when two have the same coordinates or a folder of the list does not
  exist. The other modules do not inherit that line: the effective POM of
  one was compared before and after adding it, and nothing changed.
  `validate` compiles nothing, so a module that was already broken goes
  unnoticed.
- **Anything else**, such as a property, a managed dependency or a plugin:
  the other modules inherit it. Build them as well, with `-B verify` from
  the parent's folder.

## Without Python

The templates are plain files with `{{name}}` placeholders in their
contents and in their paths:

1. Copy every file under `assets/java/base/` and under the base's folder
   into the project, keeping the directory structure. For a
   `modular-monolith`, also copy `assets/java/module/` and the folder of
   the module's base once per module, replacing `{{basePackage}}` with
   the module package and `{{moduleName}}` with the module name in those
   copies.
2. Replace the placeholders: `{{projectName}}`, `{{group}}`,
   `{{basePackage}}` and `{{javaVersion}}` come from the manifest;
   `{{basePackagePath}}` is the base package with `/` instead of `.`.
3. For `hexagonal`, take the remaining values (`{{domainPackage}}` and the
   others) from the table for the naming variant in
   `assets/java/hexagonal-namings.toml`. Each `…PackagePath` placeholder is
   the matching package with `/` instead of `.`.
4. Make `mvnw` executable.
5. For a child of a parent POM, copy `assets/java/child/` and
   `assets/java/base/src/` instead of `assets/java/base/`, and take the
   values of its placeholders from section 5.
6. Never replace a file that already exists without asking.
