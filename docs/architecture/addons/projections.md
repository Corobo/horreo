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
  `last_event_at`, which then becomes the newest of both.
- An event that arrives before the row exists inserts it with what it
  knows.

Two events with exactly the same `time` keep the state of the one
applied first.

## Where it lives

| Base | Projector | Store | Queries |
|---|---|---|---|
| `hexagonal` | `<use cases>.projection`, behind a port in `<inbound ports>.projection` | Behind a port in `<outbound ports>.projection` | `<inbound ports>.query` and `<use cases>.query` |
| `layered` | `service.projection` | A `JdbcClient` class in `repository` | `service.query` |
| `vertical-slice` | A feature with a `<Feature>Listener` and a `<Feature>Projector` | `shared.<projection>` | One feature per query |
| `modular-monolith` | Not built yet | | |

Requires `cqrs` (projections are the query side), `messaging-consumer`
and `persistence`. Rules appended to `ArchitectureTest` keep the command
side and the projections apart.

## More

- Skill: [add-projections](../../../plugins/horreo/skills/add-projections)
- Example: [java-hexagonal-shipping](../../../examples/java-hexagonal-shipping)
  keeps a read model of the orders service's orders
