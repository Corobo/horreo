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
`ArchitectureTest` passes. The architecture rules pass on empty packages
and start applying as code is added.

If the wrapper cannot download Maven, the problem is network access, not
the project. Report it; do not replace the wrapper with a local Maven.

## Without Python

The templates are plain files with `{{name}}` placeholders in their
contents and in their paths:

1. Copy every file under `assets/java/base/` and under the base's folder
   into the project, keeping the directory structure.
2. Replace the placeholders: `{{projectName}}`, `{{group}}`,
   `{{basePackage}}` and `{{javaVersion}}` come from the manifest;
   `{{basePackagePath}}` is the base package with `/` instead of `.`.
3. For `hexagonal`, take the remaining values (`{{domainPackage}}` and the
   others) from the table for the naming variant in
   `assets/java/hexagonal-namings.toml`. Each `…PackagePath` placeholder is
   the matching package with `/` instead of `.`.
4. Make `mvnw` executable.
5. Never replace a file that already exists without asking.
