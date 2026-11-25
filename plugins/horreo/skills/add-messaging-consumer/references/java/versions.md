<!-- synced from shared/references/java/versions.md; do not edit -->
# Java versions

The versions every skill uses for Java projects. They were taken from the
official release metadata on the date below and are the same ones the
verified examples build with.

Last verified: 2026-11-25

| Component | Version | Notes |
|---|---|---|
| Java | 25 | LTS |
| Spring Boot | 4.2.0 | `spring-boot-starter-parent`; manages most other versions |
| Maven | 3.10.2 | Through the wrapper |
| Maven Wrapper | 3.3.4 | `only-script` distribution: no binary in the repository |
| ArchUnit | 1.5.1 | `archunit-junit5` |
| OpenAPI Generator | 7.27.0 | `openapi-generator-maven-plugin`, `spring` generator |
| ShedLock | 7.12.0 | `shedlock-spring` and `shedlock-provider-jdbc-template` |
| Spring Modulith | 2.2.0 | Only in the `modular-monolith` base; imported with `spring-modulith-bom` |

Dependencies managed by Spring Boot take their version from the parent and
are declared **without** one. That includes JUnit, Mockito, AssertJ, the
Spring projects (Spring Kafka, Spring AMQP, Spring Security), Flyway, the
PostgreSQL driver, Jackson, Testcontainers, Micrometer and OpenTelemetry.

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
