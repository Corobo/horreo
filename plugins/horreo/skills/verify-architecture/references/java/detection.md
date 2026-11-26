<!-- synced from shared/references/java/detection.md; do not edit -->
# What detection reads in a Java project

`horreo_detect.py` describes a Java project built with Maven in the terms
of a manifest. This is what it looks at; the same tables let an agent do
it by hand. The rules behind them are in horreo's ADR 0017: an add-on is
recognised only by the pieces horreo's own add-on leaves behind.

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
| `event-sourcing` | The `EventStore` and `StoredEvent` classes, in a hexagonal base | Those classes in another base, or an Axon Framework dependency (`axon-spring-boot-starter`) |
| `saga` | A class named `…Saga` in the domain (hexagonal) | — |

Options not visible in the code take the catalog default.

The class and package names in these tables are the ones the add-on
references write. A change to what an add-on writes needs a change here
and in the detector.
