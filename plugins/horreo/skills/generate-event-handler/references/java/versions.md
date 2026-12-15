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

## Upgrade path

Used by `upgrade-java-spring-boot` to bring an older project to the
versions above. Each step changes one thing, Spring Boot or Java, and
builds on a JDK the versions of that step support. The Spring Boot
version of a step is the one its recipe sets.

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

Do not use a version that is not in these tables. If a project needs a
component that is missing here, look up its latest stable release in its
official source and tell the user which version was chosen and where it
came from.
