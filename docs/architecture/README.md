# Architecture

What each base and each add-on builds in a Java project, with a diagram
and links to the decisions behind it. The exact listings are in each
skill's `references/java.md`; these pages explain the shape.

A project is one **base**, which decides where code lives, plus any
number of **add-ons**, which add capabilities on top of it. Both are
recorded in the project's `horreo.toml`, and the catalog decides which
combinations are valid ([ADR 0001](../adr/0001-composable-bases-and-addons.md)).

```mermaid
flowchart BT
    subgraph base["One base"]
        layered
        hexagonal
        vertical_slice["vertical-slice"]
        modular_monolith["modular-monolith"]
    end
    persistence --> base
    rest_api["rest-api"] --> base
    cqrs --> base
    observability --> base
    messaging_publisher["messaging-publisher"] --> persistence
    messaging_consumer["messaging-consumer"] --> persistence
    scheduled_jobs["scheduled-jobs"] --> persistence
    auth --> rest_api
    projections --> cqrs
    projections --> messaging_consumer
    event_sourcing["event-sourcing (experimental)"] --> cqrs
    event_sourcing --> persistence
    saga["saga (experimental)"] --> messaging_consumer
    saga --> messaging_publisher
```

Arrows mean "requires". Every add-on sits on a base; the arrows between
add-ons are the `requires` of the catalog, without repeating what an
add-on already gets through another (`projections` also requires
`persistence`).

## Bases

<!-- catalog:bases:start -->
| Base | What it is | Variants | Status |
|---|---|---|---|
| [`layered`](bases/layered.md) | Controller, service and repository layers over a shared model. | — | stable |
| [`hexagonal`](bases/hexagonal.md) | Domain and application isolated from infrastructure behind ports. | Namings: `ports-and-adapters`, `clean`, `onion` | stable |
| [`vertical-slice`](bases/vertical-slice.md) | One package per feature holding its endpoint, handler and persistence. | — | stable |
| [`modular-monolith`](bases/modular-monolith.md) | One deployable split into modules with verified boundaries. | Module bases: `layered`, `hexagonal`, `vertical-slice` | stable |
<!-- catalog:bases:end -->

A `modular-monolith` is made of modules, and each module is a small
project of one of the other bases
([ADR 0010](../adr/0010-modules-are-small-projects.md)).

## Add-ons

<!-- catalog:addons:start -->
| Add-on | What it adds | Requires | Bases | Status |
|---|---|---|---|---|
| [`cqrs`](addons/cqrs.md) | Separate command and query paths; the read side may skip the domain. | — | all | stable |
| [`persistence`](addons/persistence.md) | Repositories, Flyway migrations and PostgreSQL with Testcontainers. | — | all | stable |
| [`rest-api`](addons/rest-api.md) | Contract-first OpenAPI, generated interfaces and RFC 9457 errors. | — | all | stable |
| [`messaging-publisher`](addons/messaging-publisher.md) | Outbound messaging port and adapter with a transactional outbox and relay. | `persistence` | all | stable |
| [`messaging-consumer`](addons/messaging-consumer.md) | Inbound messaging adapter with inbox idempotency, retries and dead letters. | `persistence` | all | stable |
| [`projections`](addons/projections.md) | Read models fed by events from other services, idempotent and order-tolerant. | `cqrs`, `messaging-consumer`, `persistence` | all | stable |
| [`scheduled-jobs`](addons/scheduled-jobs.md) | Scheduled jobs guarded by a distributed lock. | `persistence` | all | stable |
| [`auth`](addons/auth.md) | OAuth2 resource server with JWT, and Keycloak for local development. | `rest-api` | all | stable |
| [`observability`](addons/observability.md) | OpenTelemetry traces and metrics, structured logs and health probes. | — | all | stable |
| [`event-sourcing`](addons/event-sourcing.md) | Aggregates stored as streams of events in PostgreSQL, rebuilt by replaying them. | `cqrs`, `persistence` | `hexagonal` only | **experimental** |
| [`saga`](addons/saga.md) | Orchestrated saga: a state machine that sends commands and compensations through the outbox. | `messaging-consumer`, `messaging-publisher` | `hexagonal` only | **experimental** |
<!-- catalog:addons:end -->

The tables are generated from [catalog/](../../catalog) by
`tools/catalog_tables.py`. A **stable** add-on is used by an example in
[examples/](../../examples) that CI builds; an **experimental** one is
built in CI too, but has known gaps listed in the
[roadmap](../../ROADMAP.md).

## Rules checked on every build

Every generated project has an `ArchitectureTest` with the ArchUnit
rules of its base, extended by the add-ons that bring rules. A modular
monolith also has a `ModularityTest` that runs Spring Modulith's
verification of the module boundaries. The rules of each base are on
its page.
