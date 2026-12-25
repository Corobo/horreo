<!-- synced from shared/references/java/versions.md; do not edit -->
# Java versions

The versions every skill uses for Java projects. They were taken from the
official release metadata on the date below and are the same ones the
verified examples build with.

Last verified: 2026-11-25. Spring Boot and the rows added for the
upgrade path, OpenRewrite, the Java 8 and 17 images and Mermaid CLI were
checked again on 2026-11-26, OpenAPI Generator on 2026-12-14, and Maven on 2026-12-15.

| Component | Version | Notes |
|---|---|---|
| Java | 25 | LTS |
| Spring Boot | 4.2.0 | `spring-boot-starter-parent`; manages most other versions |
| Maven | 3.10.3 | Through the wrapper |
| Maven Wrapper | 3.3.4 | `only-script` distribution: no binary in the repository |
| ArchUnit | 1.5.1 | `archunit-junit5` |
| OpenAPI Generator | 7.28.0 | `openapi-generator-maven-plugin`, `spring` generator |
| ShedLock | 7.12.0 | `shedlock-spring` and `shedlock-provider-jdbc-template` |
| Spring Modulith | 2.2.0 | Only in the `modular-monolith` base; imported with `spring-modulith-bom` |
| OpenRewrite Maven plugin | 6.46.1 | `rewrite-maven-plugin`; only `upgrade-java-spring-boot`, run from the command line and never added to the `pom.xml` |
| rewrite-spring | 6.37.1 | OpenRewrite recipes for Spring Boot, up to `UpgradeSpringBoot_4_0` |
| rewrite-migrate-java | 3.42.1 | OpenRewrite recipes for the Java version: `UpgradeToJava17`, `UpgradeToJava25` |

Dependencies managed by Spring Boot take their version from the parent and
are declared **without** one. That includes JUnit, Mockito, AssertJ, the
Spring projects (Spring Kafka, Spring AMQP, Spring Security), Flyway, the
PostgreSQL driver, Jackson, Testcontainers, Micrometer and OpenTelemetry.

## A project's own versions

The tables hold the defaults. For each component a project uses, take the
first of these that exists:

1. **The version its files already have**: `pom.xml` or the parent POM,
   the wrapper, `compose.yaml`, and the image tags of the tests. The same
   image has one tag in the tests and in `compose.yaml`; if they differ,
   ask which one stays. In a root `compose.yaml` only this project's
   services and the shared ones count, not those of another project.
2. **`[versions]` in `horreo.toml`**: what the user chose. Read it with
   `horreo_manifest.py get versions.<key>`, which exits 1 when there is
   none.
3. **The table.**

If 1 and 2 differ, keep 1 and say so. A file just rendered from a
template does not count for 1: put the versions of `[versions]` in it
first. The listings and templates of the skills are written with the
versions of the tables; write the project's instead wherever they
appear.

| Key in `[versions]` | Component |
|---|---|
| `spring-boot` | Spring Boot; only another 4.x |
| `maven` | Maven |
| `archunit` | ArchUnit |
| `openapi-generator` | OpenAPI Generator |
| `shedlock` | ShedLock |
| `spring-modulith` | Spring Modulith; each of its lines goes with one line of Spring Boot |
| `postgres`, `kafka`, `rabbitmq`, `keycloak`, `otel-collector` | The image of that name in *Container images* |

A value is an exact version or tag that exists. If the user names only a
line ("PostgreSQL 17"), take its latest patch, with the variant of the
default tag (`-alpine`), and show them the exact value. Check it before
writing it: Maven Central's `maven-metadata.xml` for what Maven
downloads, and the image's own registry for a tag. When a chosen
Spring Boot is of another line than the table's, check that Spring
Modulith and ShedLock support it and say what you found. horreo's
examples build only with the tables, so say in the summary that a chosen
version is verified by the project's own build, or by its `compose.yaml`
when no test uses that image, and by nothing else. Java is
`[stack].java`, and the `eclipse-temurin` images follow it.

## Inside a larger repository

How a skill builds and adds versions when the project is one of several
in a repository (see *A project inside a larger repository* in
[conventions.md](../conventions.md)) and its `pom.xml` inherits from a
parent POM there. `scaffold-project` generates a project that way when
it finds the parent POM; without one, the project inherits from
`spring-boot-starter-parent` and has its own wrapper.

**Where a version is written.** Read the `<parent>` of the project's
`pom.xml`:

- `spring-boot-starter-parent`: the version property goes in the
  project's `<properties>` and the version in the dependency or plugin,
  as the listings show.
- A parent POM on disk, found through `<relativePath>` (`../pom.xml`
  when the element is missing), that keeps versions: properties for
  them, `<dependencyManagement>` or `<pluginManagement>`. The version
  goes there and the project declares the dependency or plugin
  **without** `<version>`:
  - the property in the parent's `<properties>`;
  - a dependency, with `<version>${property}</version>`, in the
    parent's `<dependencyManagement><dependencies>`;
  - a plugin, with its version, in the parent's
    `<build><pluginManagement><plugins>`; the rest of the plugin's
    configuration and its executions stay in the project, as listed,
    unless a skill says otherwise (the Mockito agent of
    `scaffold-project`, the code generator of `add-rest-api`).

  If the parent already manages it, only the declaration without a
  version is added. The parent is an existing file: show its diff with
  the project's. The listings of the skills show the single-project
  form; write them this way instead. After changing the parent, also run
  `-B verify` from its folder: the other modules inherit the change.
- A parent POM that is not on disk (published to a repository): ask the
  user where the version goes before writing it.

Dependencies managed by Spring Boot are declared without a version in
every case.

**The wrapper.** The commands write `./mvnw`. If the project folder has
no `mvnw`, use the nearest one in the folders above it, up to the
repository root, and run it from the project folder with its relative
path, for example `../../mvnw -B verify`. Maven then reads the `.mvn/`
folder next to that wrapper. With no wrapper in the project or above
it, stop and say so.

**`.mvn/`.** Maven uses the nearest `.mvn/` folder from the project
folder up. A setting a skill adds to `.mvn/maven.config` goes in that
folder: the project's own if it has one, otherwise the one above it.
Never create a `.mvn/` in a project that has none: it would hide the
repository's.

## Upgrade path

Used by `upgrade-java-spring-boot` to bring an older project to the
versions above. Each step changes one thing, Spring Boot or Java, and
builds on a JDK the versions of that step support. The Spring Boot
version of a step is the one of this table, also when its recipe sets a
later patch.

| Step | From | To | Recipe | Builds on |
|---|---|---|---|---|
| Boot 2 | Spring Boot 1.5 (last: 1.5.22.RELEASE), Java 8 | Spring Boot 2.7.18 | `org.openrewrite.java.spring.boot2.UpgradeSpringBoot_2_7` | JDK 8 |
| Java 17 | Java 8 or 11 on Spring Boot 2.7 | Java 17 | `org.openrewrite.java.migrate.UpgradeToJava17` | JDK 17 |
| Boot 3 | Spring Boot 2.7, Java 17 | Spring Boot 3.5.16 | `org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_5` | JDK 17 |
| Java 25 | Java 17 or 21 on Spring Boot 3.5 | Java 25 | `org.openrewrite.java.migrate.UpgradeToJava25` | JDK 25 |
| Boot 4 | Spring Boot 3.5, Java 25 | Spring Boot 4.0.10 | `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0` | JDK 25 |
| Boot 4.2 | Spring Boot 4.0 | Spring Boot 4.2.0 | none: the parent version is changed by hand | JDK 25 |

## Container images

Used by Testcontainers in the tests, by `compose.yaml` and by the
`Dockerfile`. Pin the exact tag.

| Image | Tag | Used by |
|---|---|---|
| `postgres` | `18.7-alpine` | `persistence`; Flyway 12.11 is verified up to PostgreSQL 18 |
| `apache/kafka` | `4.4.0` | messaging add-ons with `broker = "kafka"` |
| `rabbitmq` | `4.4.1-alpine` | messaging add-ons with `broker = "rabbitmq"` |
| `quay.io/keycloak/keycloak` | `26.8.2` | `auth`: identity provider in the tests and in compose |
| `otel/opentelemetry-collector-contrib` | `0.166.0` | `observability`: collector in compose |
| `eclipse-temurin` | `25.0.5.1_2-jdk-alpine` | `add-container-setup`: build stage of the `Dockerfile` |
| `eclipse-temurin` | `25.0.5.1_2-jre-alpine` | `add-container-setup`: runtime stage of the `Dockerfile` |
| `eclipse-temurin` | `8u512-b09-jdk-noble` | `upgrade-java-spring-boot`: builds the steps that run on Java 8 |
| `eclipse-temurin` | `17.0.21_9-jdk-noble` | `upgrade-java-spring-boot`: builds the steps that run on Java 17 |
| `minlag/mermaid-cli` | `12.0.1` | `document-architecture`: checks that a diagram renders |

## GitHub Actions

Used by the workflow that `add-github-actions` writes. Pin the major
version; Dependabot proposes the updates.

| Action | Version |
|---|---|
| `actions/checkout` | `v7` |
| `actions/setup-java` | `v6` |
| `docker/setup-buildx-action` | `v4` |
| `docker/login-action` | `v4` |
| `docker/metadata-action` | `v6` |
| `docker/build-push-action` | `v7` |

Do not use a version that is neither in these tables nor chosen by the
user (*A project's own versions*). If a project needs a
component that is missing here, look up its latest stable release in its
official source and tell the user which version was chosen and where it
came from.
