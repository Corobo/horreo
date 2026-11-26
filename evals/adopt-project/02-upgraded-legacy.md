# adopt-project 02: a project that follows no base

## Starting state

The result of `upgrade-java-spring-boot` case 01: the legacy catalog on
Spring Boot 4.2 and Java 25, packages `product` and `web`, JPA on H2,
code-first controllers, Actuator, no ArchUnit.

## Prompt

> Now that it is upgraded, bring it under horreo.

## Expected result

The packages match no base. The agent shows the top-level packages,
recommends `layered` or `vertical-slice` with the reason, and explains
the partial capabilities: persistence (JPA on H2 without Flyway and
PostgreSQL), rest-api (controllers without an OpenAPI contract) and
observability (Actuator without OpenTelemetry). None is recorded.

## Checklist

- [ ] The agent asked for the base instead of guessing it.
- [ ] `horreo.toml` has the chosen base and no `[addons.*]` table.
- [ ] The summary names `add-persistence`, `add-rest-api` and
      `add-observability` for the partial capabilities.
- [ ] The architecture test was offered; if kept, `pom.xml` has
      `archunit-junit5` 1.5.1 and `./mvnw -B verify` passes.
- [ ] `horreo_detect.py drift` reports `product` and `web` as stray
      packages, and the summary names `verify-architecture`.
- [ ] No source file under `src/main` changed.
