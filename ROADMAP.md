# Roadmap

What horreo does not do yet, in rough order of value. Nothing here is
promised by a date. An entry leaves this page when its skill exists and
an example in [examples/](examples) verifies it; that is when its
entry in [catalog/](catalog) becomes `stable`.

## Languages

The flow of every skill is already language-agnostic: the Java detail
lives in each skill's `references/java.md`, and the catalog lists the
languages each base and add-on supports. A new language means a
reference per skill, templates for `scaffold-project` and its own
verified examples.

| Language | Framework | Notes |
|---|---|---|
| Kotlin | Spring Boot (Ktor as an option) | Closest to Java: same layouts and add-ons |
| .NET | ASP.NET Core | |
| Python | FastAPI | |
| Node.js | NestJS | |

## Bases

| Base | What it would be |
|---|---|
| Backend for frontend (BFF) | An API shaped for one client, composing other services |
| gRPC service | Protobuf contract first, like `rest-api` is OpenAPI first |
| Serverless | Functions instead of a long-running service |
| Worker | No HTTP at all: only consumers and jobs |

## Frontend

Skills for a frontend that consumes the generated contracts. Not
designed yet.

## Experimental add-ons to stable

`event-sourcing` and `saga` are `experimental`
([ADR 0019](docs/adr/0019-event-sourcing-behind-the-repository-port.md),
[ADR 0020](docs/adr/0020-sagas-are-orchestrated-over-the-outbox-and-inbox.md)).
An example in `examples/` uses both and CI builds it
([java-hexagonal-checkout](examples/java-hexagonal-checkout)). They
become stable when these are built:

- Event sourcing: snapshots, upcasting of old event versions,
  projections that read the store asynchronously, importing rows that
  already exist, ids that are not UUIDs.
- Saga: RabbitMQ, a last step that cannot be undone in an aggregate that
  can be cancelled meanwhile, bringing a saga generated before deadlines
  and cancellations up to them, and an example that uses both.
- Both: the `modular-monolith` base, the `clean` and `onion` namings.

## New skills

- `model-domain`: a guided domain modelling session (aggregates, events,
  bounded contexts) that feeds the generators. Domain-driven design is a
  style composed from a base and add-ons today
  ([ADR 0009](docs/adr/0009-ddd-and-event-driven-as-styles.md)).

## Gaps in what exists

Each skill's `references/java.md` says what was built and lists the
rest under **Not built yet**. The largest gaps:

- RabbitMQ was built for the consumer on `hexagonal`, `layered` and
  `vertical-slice`, and for the publisher on `layered` and
  `vertical-slice`; on `hexagonal` the publisher reference has the
  RabbitMQ sender, but its publishing test was not run there. With
  RabbitMQ, a run of the outbox relay can outlast its lock when the
  broker stops answering, and another instance may send the same events.
  The end of a run of the relay before its lock, and the relay's own
  Kafka producer, were built only on `hexagonal`. Still not built with
  RabbitMQ: on `layered`, the publisher applied together with its first
  event, a second published event, and a consumer in a project that does
  not publish; on `hexagonal`, the generators; anything inside a module;
  a saga. The consumer was not built with Kafka on `layered` as the base
  of a project, only in a layered module.
- `add-projections` was built on `vertical-slice` with Kafka only, and
  on `layered` only inside a module; on those bases and inside a
  module it was only applied together with its first projection.
- Inside a modular monolith, modules whose base is `layered` or
  `vertical-slice` were built only for some add-ons. A Kafka consumer
  and a job were built in a layered and in a vertical-slice module (a
  job in a hexagonal module only by hand), and a Kafka publisher from
  a hexagonal module. A projection was built in a layered and in a
  vertical-slice module, fed by the module's Kafka consumer, and in the
  layered one also by a public event of another module. Not built
  inside a module: a projection in a hexagonal module, one fed by a
  source the module does not read yet, one fed by module events in a
  vertical-slice module or without `messaging-consumer`, RabbitMQ,
  a consumer in a hexagonal module, a second source, a consumer in a
  project with nothing to consume yet, a consumer or a
  job in a project that also publishes, a publisher from a module that
  is not hexagonal, the generators for events from other services, and
  `add-persistence` and `add-rest-api` applied to a vertical-slice
  module (its persistence was written by hand).
- The `onion` naming has no example.
- `generate-http-client`: OAuth 2.0 credentials of the service itself,
  the caller's token in `layered` and in a `modular-monolith`, and
  modules whose base is `layered` or `vertical-slice`.
- `add-auth`: on `layered`, the audience check, which is on by default,
  `SecurityErrorsTest`, the caller and open operations; in a
  `modular-monolith`, modules whose base is `layered` or
  `vertical-slice`, and the caller and open operations in any module. In
  hexagonal modules the audience, the `503` and `SecurityErrorsTest` were
  built only by adding them to a project that already had the add-on.
- Generators: in `hexagonal` without `cqrs`, removals, lists with a
  parameter and lists in pages through `generate-use-case` and
  `generate-endpoint`; reads and removals inside a module, the total of
  a paged list and an event for a removal through both; operations with
  `auth` through `generate-endpoint` on `layered`, on `vertical-slice`
  without `cqrs` and in a `modular-monolith`; events from a module or as
  a second version through `generate-domain-event`; one more field in a
  published event or in the answer of an operation, on the bases other than
  `hexagonal`, on it without `cqrs`, and inside a module; a field of an
  answer that only the view of `cqrs` lacks, which no skill adds to the view
  yet; a listener for a new source on `layered`, and a second event or a
  second source next to a listener on `hexagonal` without `cqrs`,
  through `generate-event-handler`; and through `generate-migration`,
  dropping a table, narrowing a type, renaming a table under a rolling
  release, changing stored values or replacing a `unique` or a `check`
  while the previous release runs, replacing either on `layered`, the
  four-release rename on `vertical-slice` and anything inside a module.
- On `vertical-slice`, each test class of a handler starts its own
  application context and its own PostgreSQL container. In a project with
  twelve features the test phase took 38.9 s that way, 16.2 s with only
  the container shared and 13.4 s with one context shared (medians of
  three runs on one machine). Planned: one container shared by the test
  run, in `add-persistence`. It needs a higher connection limit in
  PostgreSQL: with the default one, the eleventh or twelfth context
  failed.
- `upgrade-java-spring-boot`: projects with Spring Security, Spring
  Cloud or messaging, starting from Java 11 or from Java 8 with
  `maven.compiler.release`, with a parent POM of the company's own, and
  multi-module builds.
- `adopt-project` on a modular monolith without a manifest.
- Gradle builds.
