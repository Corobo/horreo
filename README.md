# horreo

[![repo-checks](https://github.com/Corobo/horreo/actions/workflows/repo-checks.yml/badge.svg)](https://github.com/Corobo/horreo/actions/workflows/repo-checks.yml)
[![examples](https://github.com/Corobo/horreo/actions/workflows/examples.yml/badge.svg)](https://github.com/Corobo/horreo/actions/workflows/examples.yml)
[![License: Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

Agent Skills that do the mechanical work of a backend project for your
coding agent: scaffold the service, apply an architecture, add
capabilities such as messaging or CQRS, and generate aggregates, use
cases, endpoints and tests, all checked by a green build.

> A *hórreo* is an Asturian granary raised on pillars: a solid structure
> on top of a base. Here, capabilities are built on top of an
> architecture.

## Why

Starting a service the right way takes days of work that is the same
every time: packages that follow the architecture, a transactional
outbox, an idempotent consumer, contract-first HTTP with proper errors,
Testcontainers, architecture tests. Asked to do it from scratch, a coding
agent improvises a different version each time.

horreo gives the agent the decisions instead. Each skill knows where
every piece goes in each architecture, which versions to use and how to
prove it works, and records what it built in a `horreo.toml` manifest so
the next skill builds on it. It is for backend developers and teams who
use coding agents and want the result to look like their best engineer
wrote it.

Today it targets **Java 25 and Spring Boot 4**; the skill flows are
language-agnostic, and other languages are on the
[roadmap](ROADMAP.md).

## Demo

<!-- TODO(adrian): record the demo (GIF or asciinema) and replace this
block with it. Script, in an empty folder with Claude Code and the plugin
installed:

1. /horreo:scaffold-project
2. Answer the interview: project "orders-service", group "com.acme",
   base "hexagonal" (ports-and-adapters), add-ons cqrs, persistence,
   rest-api and messaging-publisher with broker "kafka" (the same
   combination as examples/java-hexagonal-orders).
3. Show the generated horreo.toml and the package tree (domain,
   application, infrastructure).
4. /horreo:generate-aggregate "an Order with lines and a status".
5. ./mvnw verify, with the architecture tests and the integration
   tests.
6. End on "BUILD SUCCESS" and the test count.

Keep it under 90 seconds; speed up the build. -->

*A recording is coming.* Until then, the [examples](#examples) show
what the skills produce.

## Quickstart

In Claude Code:

```text
/plugin marketplace add Corobo/horreo
/plugin install horreo@horreo
```

Then ask for what you need, for example *"create an orders service with
hexagonal architecture that publishes events to Kafka"*, or call a skill
directly: `/horreo:scaffold-project`.

The skills follow the open [Agent Skills](https://agentskills.io)
format, so they also work in OpenAI Codex, GitHub Copilot, Cursor,
Gemini CLI and others: see [docs/install.md](docs/install.md), which
also says which installs have been tested.

Generated projects need JDK 25 and a container runtime for their tests.
The skills' scripts need Python 3.11 or newer.

## How it works: bases and add-ons

A project is one **base**, which decides where code lives, plus
**add-ons**, which add capabilities on top of it. Both are recorded in
the project's `horreo.toml`:

```toml
schema = 1
horreo-version = "0.1.0"

[project]
name = "orders-service"
group = "com.acme"
base-package = "com.acme.orders"

[stack]
language = "java"
java = 25
framework = "spring-boot"
build = "maven"

[architecture]
base = "hexagonal"
naming = "ports-and-adapters"

[addons.cqrs]

[addons.persistence]
database = "postgresql"
migrations = "flyway"

[addons.messaging-publisher]
broker = "kafka"
outbox = true
```

Every add-on and generator reads the manifest first and refuses
combinations the catalog does not support, explaining why.
`scaffold-project` applies add-ons in dependency order, and every skill
that changes code ends with the build green.

```mermaid
flowchart LR
    user(["You"])
    scaffold["scaffold-project<br/>interview"]
    manifest[("horreo.toml")]
    addons["add-* skills<br/>capabilities"]
    generators["generate-* skills<br/>aggregates, use cases,<br/>endpoints, events,<br/>HTTP clients, tests"]
    build["./mvnw verify<br/>ArchUnit + Testcontainers"]
    user --> scaffold --> manifest
    manifest --> addons --> manifest
    manifest --> generators
    addons --> build
    generators --> build
```

### Bases

<!-- catalog:bases:start -->
| Base | What it is | Variants | Status |
|---|---|---|---|
| [`layered`](docs/architecture/bases/layered.md) | Controller, service and repository layers over a shared model. | — | stable |
| [`hexagonal`](docs/architecture/bases/hexagonal.md) | Domain and application isolated from infrastructure behind ports. | Namings: `ports-and-adapters`, `clean`, `onion` | stable |
| [`vertical-slice`](docs/architecture/bases/vertical-slice.md) | One package per feature holding its endpoint, handler and persistence. | — | stable |
| [`modular-monolith`](docs/architecture/bases/modular-monolith.md) | One deployable split into modules with verified boundaries. | Module bases: `layered`, `hexagonal`, `vertical-slice` | stable |
<!-- catalog:bases:end -->

### Add-ons and compatibility

<!-- catalog:addons:start -->
| Add-on | What it adds | Requires | Bases | Status |
|---|---|---|---|---|
| [`cqrs`](docs/architecture/addons/cqrs.md) | Separate command and query paths; the read side may skip the domain. | — | all | stable |
| [`persistence`](docs/architecture/addons/persistence.md) | Repositories, Flyway migrations and PostgreSQL with Testcontainers. | — | all | stable |
| [`rest-api`](docs/architecture/addons/rest-api.md) | Contract-first OpenAPI, generated interfaces and RFC 9457 errors. | — | all | stable |
| [`messaging-publisher`](docs/architecture/addons/messaging-publisher.md) | Outbound messaging port and adapter with a transactional outbox and relay. | `persistence` | all | stable |
| [`messaging-consumer`](docs/architecture/addons/messaging-consumer.md) | Inbound messaging adapter with inbox idempotency, retries and dead letters. | `persistence` | all | stable |
| [`projections`](docs/architecture/addons/projections.md) | Read models fed by events from other services, idempotent and order-tolerant. | `cqrs`, `messaging-consumer`, `persistence` | all | stable |
| [`scheduled-jobs`](docs/architecture/addons/scheduled-jobs.md) | Scheduled jobs guarded by a distributed lock. | `persistence` | all | stable |
| [`auth`](docs/architecture/addons/auth.md) | OAuth2 resource server with JWT, and Keycloak for local development. | `rest-api` | all | stable |
| [`observability`](docs/architecture/addons/observability.md) | OpenTelemetry traces and metrics, structured logs and health probes. | — | all | stable |
| [`event-sourcing`](docs/architecture/addons/event-sourcing.md) | Aggregates stored as streams of events in PostgreSQL, rebuilt by replaying them. | `cqrs`, `persistence` | `hexagonal` only | **experimental** |
| [`saga`](docs/architecture/addons/saga.md) | Orchestrated saga: a state machine that sends commands and compensations through the outbox. | `messaging-consumer`, `messaging-publisher` | `hexagonal` only | **experimental** |
<!-- catalog:addons:end -->

Generated from [catalog/](catalog). **Experimental** add-ons are built
in CI by one example, but have known gaps listed in the
[roadmap](ROADMAP.md). Each page in
[docs/architecture/](docs/architecture) explains what an add-on builds
in each base, with a diagram.

## Skills

26 skills, each a self-contained folder under
[plugins/horreo/skills/](plugins/horreo/skills).

| Family | Skill | What it does |
|---|---|---|
| Core | [`scaffold-project`](plugins/horreo/skills/scaffold-project) | Interviews you, writes `horreo.toml`, generates the base, applies the add-ons and builds |
| Core | [`adopt-project`](plugins/horreo/skills/adopt-project) | Detects the base and add-ons of an existing project and writes its manifest |
| Core | [`verify-architecture`](plugins/horreo/skills/verify-architecture) | Compares the code with the manifest, runs the architecture rules and proposes fixes |
| Core | [`document-architecture`](plugins/horreo/skills/document-architecture) | Writes the architecture section of the README, a Mermaid diagram and ADRs |
| Add-on | [`add-rest-api`](plugins/horreo/skills/add-rest-api) | Contract-first OpenAPI, generated interfaces, RFC 9457 errors |
| Add-on | [`add-persistence`](plugins/horreo/skills/add-persistence) | PostgreSQL, JPA, Flyway, Testcontainers |
| Add-on | [`add-messaging-publisher`](plugins/horreo/skills/add-messaging-publisher) | Kafka or RabbitMQ with a transactional outbox |
| Add-on | [`add-messaging-consumer`](plugins/horreo/skills/add-messaging-consumer) | Kafka or RabbitMQ listeners with an inbox, retries and dead letters |
| Add-on | [`add-cqrs`](plugins/horreo/skills/add-cqrs) | Separate commands and queries |
| Add-on | [`add-projections`](plugins/horreo/skills/add-projections) | Read models from other services' events |
| Add-on | [`add-scheduled-jobs`](plugins/horreo/skills/add-scheduled-jobs) | Jobs under a ShedLock distributed lock |
| Add-on | [`add-auth`](plugins/horreo/skills/add-auth) | OAuth2 resource server with JWT and Keycloak |
| Add-on | [`add-observability`](plugins/horreo/skills/add-observability) | OpenTelemetry traces and metrics, structured logs, probes |
| Add-on | [`add-event-sourcing`](plugins/horreo/skills/add-event-sourcing) | Event-sourced aggregates behind the repository port (experimental) |
| Add-on | [`add-saga`](plugins/horreo/skills/add-saga) | Orchestrated saga with compensations (experimental) |
| Generator | [`generate-aggregate`](plugins/horreo/skills/generate-aggregate) | Aggregate, value objects, repository, migration and tests |
| Generator | [`generate-use-case`](plugins/horreo/skills/generate-use-case) | Command or query, its port, handler and tests with fakes |
| Generator | [`generate-endpoint`](plugins/horreo/skills/generate-endpoint) | OpenAPI operation, implementation, web and end-to-end tests |
| Generator | [`generate-domain-event`](plugins/horreo/skills/generate-domain-event) | Domain event published through the outbox or between modules |
| Generator | [`generate-event-handler`](plugins/horreo/skills/generate-event-handler) | Idempotent listener for an event, wired to a use case |
| Generator | [`generate-http-client`](plugins/horreo/skills/generate-http-client) | Call to another service: port, adapter with timeouts and clear errors, tests against a stub |
| Generator | [`generate-migration`](plugins/horreo/skills/generate-migration) | Next Flyway migration with the model kept in step |
| Generator | [`generate-tests`](plugins/horreo/skills/generate-tests) | Tests of the kind each layer calls for |
| Delivery | [`add-container-setup`](plugins/horreo/skills/add-container-setup) | Multi-stage Dockerfile and a `compose.yaml` with what the add-ons need (for a service inside a monorepo, the blocks for the root one) |
| Delivery | [`add-github-actions`](plugins/horreo/skills/add-github-actions) | CI workflow: build, tests and image (for a service inside a monorepo, given for the repository root) |
| Upgrade | [`upgrade-java-spring-boot`](plugins/horreo/skills/upgrade-java-spring-boot) | Java 8 / Spring Boot 1.x–3.x to Java 25 / Spring Boot 4, one step at a time with OpenRewrite |

Every skill has test cases, with a checklist that can be run, in
[evals/](evals).

## Examples

Seven services of one small shop, built by following the skills (in
the first five the domain code was written by hand before the
generators existed; the billing and checkout services came entirely
from the skills), each
with its `horreo.toml`. CI builds every one with `./mvnw -B verify`,
Testcontainers included.

| Example | Base | Add-ons |
|---|---|---|
| [java-layered-catalog](examples/java-layered-catalog) | `layered` | `persistence`, `rest-api` |
| [java-hexagonal-orders](examples/java-hexagonal-orders) | `hexagonal` | `cqrs`, `persistence`, `rest-api`, `messaging-publisher` (Kafka), `scheduled-jobs` |
| [java-hexagonal-shipping](examples/java-hexagonal-shipping) | `hexagonal` | `cqrs`, `persistence`, `messaging-consumer` (RabbitMQ), `projections` |
| [java-vertical-slice-inventory](examples/java-vertical-slice-inventory) | `vertical-slice` | `persistence`, `rest-api`, `messaging-consumer` (Kafka) |
| [java-clean-billing](examples/java-clean-billing) | `hexagonal` (clean) | `persistence`, `rest-api` |
| [java-hexagonal-checkout](examples/java-hexagonal-checkout) | `hexagonal` | `cqrs`, `persistence`, `rest-api`, Kafka publisher and consumer, `event-sourcing`, `saga` |
| [java-modular-monolith-shop](examples/java-modular-monolith-shop) | `modular-monolith` (three hexagonal modules) | `persistence`, `rest-api`, `auth`, `observability`, plus Dockerfile, compose and CI |

More in [examples/README.md](examples/README.md).

## Design principles

- **Composable, recorded, validated.** One base plus add-ons, written
  down in a manifest and checked against a catalog
  ([ADR 0001](docs/adr/0001-composable-bases-and-addons.md),
  [ADR 0004](docs/adr/0004-toml-manifest-and-stdlib-python.md)).
- **Open format, portable skills.** Agent Skills packaged as a Claude
  Code marketplace; every skill works copied on its own
  ([ADR 0002](docs/adr/0002-agent-skills-and-claude-code-marketplace.md),
  [ADR 0008](docs/adr/0008-self-contained-skills.md)).
- **Scripts for what is deterministic, the agent for the rest.**
  Validation, ordering, rendering, detection and diagrams are scripts
  with tests; project code comes from references
  ([ADR 0003](docs/adr/0003-hybrid-code-generation.md)).
- **A framework-free core.** In hexagonal, wiring and transactions live
  in configuration, not in use cases
  ([ADR 0005](docs/adr/0005-wiring-and-transactions-outside-application.md)).
- **No lost events.** Outbox, inbox and at-least-once delivery, in one
  CloudEvents-compatible envelope for Kafka and RabbitMQ
  ([ADR 0006](docs/adr/0006-outbox-inbox-and-at-least-once-delivery.md),
  [ADR 0007](docs/adr/0007-cloudevents-envelope.md)).
- **Styles are compositions.** DDD and event-driven are presets of a
  base and add-ons, not bases
  ([ADR 0009](docs/adr/0009-ddd-and-event-driven-as-styles.md)).
- **Nothing is done until the build is green.** Every skill that
  changes code ends with `./mvnw verify` and the architecture tests;
  every reference says what was actually built and what was not.

All 35 decisions are in [docs/adr/](docs/adr).

## Roadmap

Kotlin, .NET, Python and Node.js; BFF, gRPC, serverless and worker
bases; a frontend; and `event-sourcing` and `saga` made stable. See
[ROADMAP.md](ROADMAP.md).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md). All
repository checks run with `tools/check.sh`.

## About the author

Built by **Adrián Jiménez Villarreal**, backend engineer focused on Java
and Spring, hexagonal architecture, domain-driven design, CQRS and
event-driven systems.

- GitHub: [Corobo](https://github.com/Corobo)
- LinkedIn: [adrianjv-dev](https://www.linkedin.com/in/adrianjv-dev/)

## License

[Apache-2.0](LICENSE)
