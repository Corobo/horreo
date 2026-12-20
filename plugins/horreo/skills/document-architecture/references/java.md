# Documenting the architecture of a Java project

The README section, the texts for each base and add-on, and the decision
record template. Package layouts are in
[java/layouts.md](java/layouts.md).

`<skill>` below is this skill's folder. Commands run from the project
root. `<base package>` is `project.base-package` from the manifest.

**Built:** the diagram of each of the five verified examples, rendered
with Mermaid CLI, and the whole section with five decision records
written by an agent following only this skill on the modular monolith
example, run twice with no change the second time. **Not built yet:** a
folder of existing decision records with its own template, a superseding
record, and a section on the other bases.

## The README section

Everything the skill owns sits between two markers. Write them exactly
like this, so a later run finds them:

````markdown
<!-- horreo:architecture:start -->
## Architecture

<two or three sentences on the base, from "Bases" below, naming the
real packages or modules>

```mermaid
<output of horreo_diagram.py>
```

Arrows point the way dependencies may go. <which tests check the rules,
on every build: `ArchitectureTest`; in a modular monolith,
`ModularityTest` for the boundaries between modules and each module's
`ArchitectureTest` for its own base>

| Capability | What it adds | Where it lives |
|---|---|---|
| <one row per add-on in the manifest, from "Add-ons" below> |

Decisions: [0001 <title>](docs/adr/0001-….md), …

API: [openapi.yaml](src/main/resources/openapi.yaml)
<!-- horreo:architecture:end -->
````

- The heading level follows the README: if its sections are `##`, the
  section is `##`.
- In a modular monolith, write a package of a module as
  `<module>.<package inside the module>`, for example
  `<module>.infrastructure.adapter.out.persistence`.
- A hexagonal base or module without `naming` in the manifest uses the
  default naming, `ports-and-adapters`.
- Without add-ons, leave the table out and say the project has no
  capabilities beyond its base yet.
- Link only contracts that exist: `src/main/resources/openapi.yaml`, or
  one per module under `src/main/resources/openapi/`, and
  `src/main/resources/asyncapi.yaml`.
- A new README gets a title (the project name) and one sentence on what
  the service does, asked from the user, above the section.

### Bases

| Base | Text |
|---|---|
| `layered` | Code is split by technical layer: `controller` receives HTTP requests, `service` holds the business logic and transaction boundaries, `repository` accesses data and `model` holds the entities. Each layer only calls the one below it. |
| `hexagonal` | The domain (`<domain package>`) and the use cases (`<use cases package>`) do not depend on any framework. They talk to the outside through ports; adapters in `<adapters package>` implement them for HTTP, messaging and the database, and beans and transactions are wired in `<configuration package>`. Name the naming variant when it is `clean` or `onion`. |
| `vertical-slice` | Code is grouped by use case: each package under `features` holds one operation, reaction to an event or job, with its own types. What several features share lives in `shared`. Features do not depend on each other. |
| `modular-monolith` | One deployable split into modules (`<module>`, …), each a small project of its own base. Modules use each other only through the public types in the module package, by calling an interface or listening to an event; Spring Modulith checks it in `ModularityTest`. `shared` holds configuration and building blocks, not business logic. |

The packages of each hexagonal naming variant are in
[java/layouts.md](java/layouts.md).

### Add-ons

| Add-on | What it adds | Where it lives |
|---|---|---|
| `cqrs` | Commands that change state and queries that return read models, through separate ports and handlers | `command` and `query` sub-packages of the inbound ports and use cases (hexagonal), of `service` (layered), or handlers named `…CommandHandler` and `…QueryHandler` (vertical slice) |
| `persistence` | PostgreSQL through Spring Data JPA, schema in Flyway migrations, integration tests against a PostgreSQL container | Migrations in `src/main/resources/db/migration`; the persistence adapter, the `repository` package or the repositories of features and `shared` |
| `rest-api` | HTTP API defined first in OpenAPI; interfaces generated from the contract; errors as RFC 9457 problem details | The contract under `src/main/resources`; the controllers or endpoints that implement the generated interfaces |
| `messaging-publisher` | Events published to <Kafka or RabbitMQ> through a transactional outbox and a relay, in a CloudEvents-compatible envelope | The outbox, the relay and the sender in the outbound messaging adapter (or `shared.messaging`) |
| `messaging-consumer` | Events consumed from <Kafka or RabbitMQ>, each processed once thanks to an inbox table, with retries and dead letters | The listeners in the inbound messaging adapter or in their features; the inbox next to them or in `shared.messaging` |
| `projections` | Read models built from other services' events, tolerant to duplicates and to events out of order | The projection ports and projector (hexagonal), `service.projection` (layered), or a feature with a `…Projector` (vertical slice) |
| `scheduled-jobs` | Scheduled jobs that run on one instance at a time, under a ShedLock lock | The `…Job` classes in the scheduling adapter, the `scheduling` package or their features |
| `auth` | The API as an OAuth2 resource server: JWT validated against the identity provider, roles checked per operation; Keycloak for local development | The security configuration; `@PreAuthorize` on the HTTP adapters |
| `observability` | Traces and metrics exported over OTLP, structured logs with trace ids, health and readiness probes | Configuration in `application.yaml` and an `ObservabilityConfiguration` in the configuration package (`shared.config` in a modular monolith); no code in the business packages |
| `event-sourcing` | Aggregates stored as streams of events and rebuilt by replaying them, with an optimistic lock on each stream's version and a current-state view kept in the same transaction (experimental) | `EventStore` in the `eventstore` package of the outbound adapters; the codec, projector and event-sourced repository of each aggregate in the persistence adapter |
| `saga` | A process across services orchestrated by a state machine: commands and compensations sent through the outbox, replies read through the inbox (experimental) | The `…Saga` class and its commands in the domain; its listener, its command sender and the storage of its state in the adapters |

Fill in the broker from the manifest, and replace the generic place with
the real package when there is one.

## Decision records

One record per choice: the base (with its naming or modules) and each
add-on. Before writing, list the folder and read the existing records:

- A record this skill wrote carries a marker between its title and its
  status: `<!-- horreo:decision base=<base> -->` or
  `<!-- horreo:decision addon=<name> -->`. A choice that already has its
  marker is not written again. One record covers the base, with the
  modules and their bases or the naming; module bases get no record of
  their own.
- The next record takes the next free number, with the width the folder
  uses; in a new folder, four digits starting at `0001`. New records go
  in order: the base first, then the add-ons in the manifest's order.
- The file name is the number and the title in lowercase kebab case:
  `0002-store-data-in-postgresql-with-flyway-migrations.md`.
- If the folder has its own template (Status, Date, Deciders…), follow
  it instead of the one below.

Template:

```markdown
# <number>. <title>

<!-- horreo:decision <base=name | addon=name> -->

Status: accepted
Date: <today, YYYY-MM-DD>

## Context

<one paragraph: what the project needed, in its own terms>

## Decision

<one paragraph from the table below, with the project's own values:
broker, modules, naming, packages>

## Consequences

<two to four bullets: what it makes easy, what it costs>
```

| Choice | Title | Decision in short |
|---|---|---|
| `layered` | Organise the code in layers | Controllers, services, repositories and model in separate packages; each layer calls only the one below; checked by ArchUnit |
| `hexagonal` | Keep the domain and use cases free of frameworks | Ports and adapters with the named naming variant; wiring and transactions in configuration, not in use cases; checked by ArchUnit |
| `vertical-slice` | Group the code by use case | One package per feature, `shared` for what several need; no dependencies between features; checked by ArchUnit |
| `modular-monolith` | Split the application into modules | The named modules with their bases; calls through interfaces or events through the public API only; checked by Spring Modulith |
| `cqrs` | Separate commands from queries | Different ports and handlers for each side; queries return views and never aggregates |
| `persistence` | Store data in PostgreSQL with Flyway migrations | JPA for the model, every schema change as a versioned migration, tests against a real PostgreSQL |
| `rest-api` | Define the HTTP API contract first | OpenAPI document as the source; generated interfaces; problem details for errors |
| `messaging-publisher` | Publish events through a transactional outbox | Events stored with the change in one transaction and relayed to <broker>; delivered at least once |
| `messaging-consumer` | Consume events idempotently | An inbox row per processed event in the same transaction as its effect; retries, then dead letters |
| `projections` | Build read models from events | Upserts that ignore duplicates and older events |
| `scheduled-jobs` | Run scheduled jobs under a distributed lock | ShedLock on the database, so only one instance runs each job |
| `auth` | Protect the API as an OAuth2 resource server | JWT bearer tokens, roles from the identity provider, checks on each operation |
| `observability` | Export traces and metrics with OpenTelemetry | OTLP to a collector; logs on the console with the trace id; health probes |
| `event-sourcing` | Store aggregates as their events | An append-only stream per aggregate in PostgreSQL behind the repository port; versions as the optimistic lock; stored JSON pinned by tests |
| `saga` | Orchestrate a process across services with compensations | A state machine in the domain started by an event; commands through the outbox, replies through the inbox; a version on its state |

Write the context from the project, not from horreo: why this service
needed the capability. If the reason is not known, ask the user once;
otherwise write what the code shows (for example "the service publishes
`OrderPlaced` to Kafka for the shipping service").

## Checking the diagram

If a container runtime is available, render the diagram to check its
syntax:

```bash
check=$(mktemp -d)
python3 <skill>/scripts/horreo_diagram.py > "$check/architecture.mmd"
docker run --rm -u "$(id -u):$(id -g)" -v "$check":/data "minlag/mermaid-cli:12.0.1" -i /data/architecture.mmd -o /data/architecture.svg
```

The block in the README must be that output unchanged; compare them if
it was edited. Delete the folder afterwards.

The image tag is the one in [java/versions.md](java/versions.md). It
exits 0 and writes the SVG when the syntax is valid. GitHub renders
`mermaid` code blocks in Markdown, so the README needs no image.

## Without Python

Draw the diagram by hand following the same shape: for `hexagonal`, the
inbound adapter packages, the ports, the use cases, the domain and the
outbound adapter packages, with arrows inwards; for `layered`, the
layers top to bottom; for `vertical-slice`, each feature with an arrow
to each `shared` package it imports; for `modular-monolith`, each module
with an arrow to each module whose package it imports.
