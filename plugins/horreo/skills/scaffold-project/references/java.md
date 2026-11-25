# Scaffolding a Java project

Stack: Java, Spring Boot and Maven with the wrapper. Exact versions are in
[java/versions.md](java/versions.md); the templates already pin them.
Package layouts and architecture rules are in
[java/layouts.md](java/layouts.md).

`<skill>` below is this skill's folder. Commands run from the project root,
where `horreo.toml` already exists and validates.

## Requirements

- A JDK of the version in the manifest's `[stack].java`. Check with
  `java -version`. If it is missing or older, stop and tell the user; do
  not lower the version in the manifest to match the machine.
- No Maven installation is needed. The wrapper downloads it on first use,
  which requires network access.

## 1. Render the common files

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

3. Add Spring Modulith to `pom.xml`. The version property, next to the
   others:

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

```bash
./mvnw -B verify
```

Expected: the build succeeds, `ApplicationTests` passes and every rule in
`ArchitectureTest` passes (in a `modular-monolith`, `ModularityTest` and
the `ArchitectureTest` of each module). The architecture rules pass on
empty packages and start applying as code is added.

If the wrapper cannot download Maven, the problem is network access, not
the project. Report it; do not replace the wrapper with a local Maven.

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
5. Never replace a file that already exists without asking.
