<!-- synced from shared/references/choosing.md; do not edit -->
# Choosing a base and add-ons

Use this to guide the user during scaffolding. Recommend the simplest
option that fits; every add-on can be applied later with the same result.

## Presets

Presets are shortcuts defined in `assets/catalog/presets.toml`. Offer them
first, then let the user add or remove add-ons.

| Preset | Fits when | Expands to |
|---|---|---|
| `crud-service` | The service mostly stores and returns data; rules are validation | `layered` + rest-api, persistence |
| `ddd-service` | There are real business rules and invariants worth protecting | `hexagonal` + rest-api, persistence, cqrs |
| `event-driven-service` | The service publishes facts and reacts to other services | `hexagonal` + rest-api, persistence, cqrs, messaging-publisher, messaging-consumer |
| `read-model-service` | The service answers queries from data owned by other services | `hexagonal` + rest-api, persistence, cqrs, messaging-consumer, projections |
| `modular-monolith` | Several bounded contexts, one team, one deployable | `modular-monolith` + rest-api, persistence |

A preset leaves no trace: the manifest lists the base and the add-ons.

## Choosing a base

| Base | Choose it when | Avoid it when |
|---|---|---|
| `layered` | CRUD over a database, small team, short-lived or simple service | Business rules are complex or the technology is expected to change |
| `hexagonal` | The domain has rules worth testing in isolation; several inbound or outbound technologies | The service is a thin CRUD wrapper: the indirection costs more than it gives |
| `vertical-slice` | Features are independent and change separately; little shared domain logic | Many features share the same invariants |
| `modular-monolith` | Several bounded contexts that do not justify separate deployments yet | A single small context |

Hexagonal has three naming variants (`ports-and-adapters`, `clean`,
`onion`). They differ only in package names. Use the one the team already
speaks; default to `ports-and-adapters`.

## Domain-driven design

DDD is a way of modelling, not a base. Tactical DDD (aggregates, value
objects, domain events, repositories) lives in the domain of a `hexagonal`
service. Strategic DDD (bounded contexts) maps to separate services or to
the modules of a `modular-monolith`. A user asking for "DDD" usually wants
the `ddd-service` preset.

## Event-driven architecture

Event-driven is what results from combining add-ons, on any base:

| Need | Add-on |
|---|---|
| Publish facts reliably | `messaging-publisher` (transactional outbox) |
| React to other services | `messaging-consumer` (idempotent, with retries and dead letters) |
| Query data owned elsewhere | `projections` |
| Keep every change of an aggregate as its history | `event-sourcing` (experimental, `hexagonal` only) |
| Coordinate a process across services | `saga` (experimental, `hexagonal` and Kafka only) |

Events add operational cost: a broker, eventual consistency, duplicate and
out-of-order delivery. Recommend them when services must stay decoupled or
available independently, not as a default.

## Choosing a broker

| Broker | Choose it when |
|---|---|
| `kafka` | Events are a log to replay, ordering per key matters, throughput is high, several consumers read the same stream |
| `rabbitmq` | Work is routed to queues, per-message acknowledgement and flexible routing matter more than replay |

The port and the event envelope are the same for both; only the adapter
changes.
