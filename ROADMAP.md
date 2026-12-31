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
  The saga was built once with `clean`, by moving the packages of a
  finished project with a script.

## New skills

- `model-domain`: a guided domain modelling session (aggregates, events,
  bounded contexts) that feeds the generators. Domain-driven design is a
  style composed from a base and add-ons today
  ([ADR 0009](docs/adr/0009-ddd-and-event-driven-as-styles.md)).

## Gaps in what exists

Each skill's `references/java.md` says what was built and lists the
rest under **Not built yet**. The largest gaps:

- RabbitMQ was built for the publisher and the consumer on `hexagonal`
  (with `cqrs`; without it, only the consumer together with its first
  listener, from the listings by a script and not by an agent), `layered`
  and `vertical-slice`. With RabbitMQ, a run of the outbox relay can
  outlast its lock when the broker stops answering, and another instance
  may send the same events. Still not built with RabbitMQ: on `layered`, a
  second published event; on `hexagonal`, without `cqrs`, the publisher
  and anything through the generators, and with it, through `generate-domain-event`,
  anything but an event and one more field in it; anything inside a
  module; a saga.
- `add-projections` was built with RabbitMQ, on `layered`, only as the
  first listener of a project and, on `vertical-slice`, only in a new
  project; inside a module it was only applied together with its first
  projection.
- Inside a modular monolith, modules whose base is `layered` or
  `vertical-slice` were built only for some add-ons. A Kafka consumer
  and a job were built in a module of each of the three bases, and a
  Kafka publisher from a hexagonal module. A projection was built in a
  layered and in a vertical-slice module, fed by the module's Kafka
  consumer, and in the layered one also by a public event of another
  module. Not built inside a module: a projection in a hexagonal module,
  one fed by a source that a layered module does not read yet, one fed by
  module events in a vertical-slice module or without
  `messaging-consumer`, RabbitMQ, a consumer in a project with nothing to
  consume yet, a job added to a project where `messaging-publisher` has
  already set ShedLock up, a publisher from a module that is not
  hexagonal, the generator for events from other services in a layered
  module, and `add-persistence` and `add-rest-api` applied to a
  vertical-slice module (its persistence was written by hand).
- The `onion` naming has no example.
- `generate-http-client`: OAuth 2.0 credentials of the service itself,
  the caller's token in `layered` and in a `modular-monolith`, and
  modules whose base is `layered` or `vertical-slice`.
- `add-auth` in a `modular-monolith`: the caller and an open operation in
  a hexagonal module, an open operation in a layered one, and the caller
  in an endpoint of a vertical-slice one. In hexagonal modules the
  audience, the `503` and `SecurityErrorsTest` were built only by adding
  them to a project that already had the add-on.
- Generators: a read of one thing inside a hexagonal module, lists and
  removals inside any module, the total of a paged list and an event for
  a removal, through `generate-use-case` and `generate-endpoint`; on
  `layered` with `cqrs`, a list without arguments, and through
  `generate-endpoint` also an action and anything without `auth`; an
  error with fields of its own on `layered` without `cqrs`, on
  `vertical-slice` and inside a module;
  operations with `auth` through `generate-endpoint` in a hexagonal
  module, an open one in a layered module, and one that reads the caller
  in a vertical-slice module; events from a layered or a vertical-slice
  module, and a second version of one anywhere but on `hexagonal` with
  `cqrs`, through `generate-domain-event`; one more field in a published
  event on `layered` with `cqrs` and in a layered or a vertical-slice
  module, and in the answer of an operation on `layered` with `cqrs`, on
  `vertical-slice` without it and in a hexagonal or a vertical-slice
  module; a field of an answer that only the view of `cqrs` lacks, which
  no skill adds to the view yet; on `layered`, through
  `generate-event-handler`, a listener for a second source with RabbitMQ
  and one for a new source without `cqrs`; with RabbitMQ, through that
  skill, the first listener of a project that publishes and had nothing
  to consume; and through
  `generate-migration`, dropping a table, narrowing a type, renaming a
  table under a rolling release, changing stored values or replacing a
  `unique` or a `check` while the previous release runs, the
  four-release rename on `vertical-slice`, and inside a module anything
  but a `unique` or a `check` replaced and a `unique nulls not
  distinct`, each in one module base.
- In the tests, each whole application that a class starts with a
  configuration of its own (a spy, `@AutoConfigureMockMvc`) has a broker
  of its own; PostgreSQL is one for the whole build. With Kafka, three of
  them took up to 1.6 GB and nine up to 4.0 GB. Sharing the broker is not
  planned: with three it saved no time, and it depends on Spring pausing
  the contexts it is not using.
- On `vertical-slice`, each test class of a handler still starts an
  application context of its own.
- `upgrade-java-spring-boot`: projects with Spring Security, Spring
  Cloud or messaging, starting from Java 11 or from Java 8 with
  `maven.compiler.release`, with a parent POM of the company's own, and
  multi-module builds.
- `adopt-project` on a modular monolith without a manifest.
- Gradle builds.
