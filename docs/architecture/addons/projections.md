# Add-on `projections`

Read models built locally from the events of other services, so queries
never have to call those services. Each projection tolerates duplicate
events and events that arrive out of order.

```mermaid
flowchart LR
    broker[["Events from<br/>another service"]]
    listener["Listener<br/>(inbox skips duplicates)"]
    projector["Projector"]
    upsert["One upsert per event"]
    table[("Projection table<br/>+ last_event_at")]
    query["Query handler"]
    caller(["Caller"])
    broker --> listener --> projector --> upsert --> table
    caller --> query -- reads --> table
```

How one statement applies an event:

- Facts the event carries fill their columns in any order (`coalesce`
  keeps a value already there).
- State columns change only if the event is newer than the row's
  `last_event_at`, which then becomes the newest of both. State columns
  that not every event brings have a time for each group instead.
- An event that arrives before the row exists inserts it with what it
  knows.

Two events with exactly the same `time` keep the state of the one
applied first.

## Where it lives

| Base | Projector | Store | Queries |
|---|---|---|---|
| `hexagonal` | `<use cases>.projection`, behind a port in `<inbound ports>.projection` | Behind a port in `<outbound ports>.projection` | `<inbound ports>.query` and `<use cases>.query` |
| `layered` | `service.projection` | A `JdbcClient` class in `repository`, with its change and its row | `service.query`, which maps the row to a view |
| `vertical-slice` | A feature with a `<Feature>Listener` and a `<Feature>Projector` | `shared.<projection>` | One feature per query, with a `<Feature>QueryHandler` |
| `modular-monolith` | In the module, as the module's base says; nothing in the application's `shared` | In the module (`<module>.repository`, or `<module>.shared.<projection>` in a vertical-slice module); the table is `<module>_<projection>` | In the module |

Built: `hexagonal` in the example below; `vertical-slice` with Kafka on
a copy of `java-vertical-slice-inventory`, and in a new project where the
projection is the first consumer, there with RabbitMQ too; `layered`
with Kafka, written together with its listener, both as the first
listener of the project and next to the listener of another source, and in
a listener that already existed, and with RabbitMQ as the first listener
of the project, as on `hexagonal`; inside a modular monolith, with Kafka, in
a layered module and in a vertical-slice module. In the
layered module the projection was also fed by a public event of another
module, through an `@ApplicationModuleListener` next to the projector,
with no inbox: the upsert alone absorbs a repeated event. Not built yet: a
`hexagonal` module, RabbitMQ on `layered` in a listener that already
exists, inside a module and, on `vertical-slice`, in a project that
already exists, a projection fed by a source that nothing reads yet in a
module (except, with Kafka, in a vertical-slice one), and module events feeding a
vertical-slice module or a project without `messaging-consumer`.

Requires `cqrs` (projections are the query side), `messaging-consumer`
and `persistence`. Rules appended to `ArchitectureTest` keep the command
side and the projections apart.

## More

- Skill: [add-projections](../../../plugins/horreo/skills/add-projections)
- Example: [java-hexagonal-shipping](../../../examples/java-hexagonal-shipping)
  keeps a read model of the orders service's orders
