# Add-on `event-sourcing` (experimental)

An aggregate is stored as the stream of events that changed it, in a
PostgreSQL table, and rebuilt by replaying them. The repository port
does not change, so the use cases do not either
([ADR 0019](../../adr/0019-event-sourcing-behind-the-repository-port.md)).

**Experimental:** `hexagonal` base only. It was built on scratch copies
of the orders and shipping examples and applied cold by an agent
following the skill, then used from scratch in
[java-hexagonal-checkout](../../../examples/java-hexagonal-checkout),
which CI builds. The gaps that keep it experimental are in the
[roadmap](../../../ROADMAP.md).

```mermaid
flowchart LR
    usecase["Use case"]
    port["OrderRepository<br/>(port, unchanged)"]
    adapter["OrderEventSourcedRepository"]
    codec["Codec<br/>event ⇄ JSON"]
    store[("stored_event<br/>unique (stream, version)")]
    projector["Projector"]
    view[("Current-state view<br/>(the old table)")]
    queries["Queries and finders"]
    usecase --> port
    adapter -- implements --> port
    adapter --> codec
    adapter -- "append new events" --> store
    adapter -- "same transaction" --> projector --> view
    queries -- read --> view
```

- The aggregate is the fold of its events: each change records an event
  and applies it; `restore(history)` replays them.
- Two writers that load the same version collide on the unique key; the
  loser gets an optimistic locking failure (a 409 with `rest-api`).
- A test per aggregate pins the stored JSON in both directions, because
  stored events are read for as long as the stream lives.
- The table the aggregate was stored in before becomes a view, kept up
  to date in the same transaction, so queries do not change.
- Generators that would assign state to an event-sourced aggregate stop
  and say why.

**Not built:** snapshots, upcasting of old event versions, asynchronous
projections over the whole store, importing existing rows, the `clean`
and `onion` namings, ids that are not UUIDs. They are on the
[roadmap](../../../ROADMAP.md).

## More

- Skill: [add-event-sourcing](../../../plugins/horreo/skills/add-event-sourcing)
