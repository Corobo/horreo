# 0019. Event sourcing lives behind the repository port

Status: accepted (the `event-sourcing` add-on is experimental)

## Context

The `event-sourcing` add-on stores an aggregate as the sequence of events
that changed it instead of as its current state. The brief asks for an
event store, rehydration of aggregates and optional snapshots, and marks
the add-on experimental.

A project that reaches for it already has, from the other add-ons:

- aggregates that record domain events and use cases that save the
  aggregate and then hand its events to the publisher
  (`generate-aggregate`, `generate-domain-event`);
- a repository port per aggregate, implemented by a JPA adapter that
  maps the aggregate to tables (`add-persistence`);
- a query side that reads views through read ports (`add-cqrs`, which
  the add-on requires);
- PostgreSQL, Flyway and `JdbcClient`, and an outbox for integration
  events (`add-messaging-publisher`).

The question is how much of that changes when one aggregate becomes
event sourced.

## Decision

**The repository port stays; the adapter behind it changes.** Use cases
keep calling `save` and `findById` and do not know how the aggregate is
stored. The adapter appends the new events to the aggregate's stream and
replays the stream to load it. The hexagonal rules apply unchanged.

**The event store is one PostgreSQL table, written with `JdbcClient`.**
No event-sourcing framework or separate database. A stream is one
aggregate instance (`stream_type`, `stream_id`); each event has the next
`version` of its stream, and a unique constraint on the three columns is
the optimistic lock: an append that expected an older version fails with
Spring's `OptimisticLockingFailureException`, and the transaction rolls
back. With the `rest-api` add-on that answers `409 Conflict`. A global
`position` column orders all events for a future reader of the whole
store. Events are never updated or deleted.

**The aggregate is the fold of its events.** Every change goes through
one private `apply` method per event, both when the change happens and
when the history is replayed by `restore(history)`, so the two paths
cannot disagree. The aggregate keeps two lists: the events not yet
stored, read by the repository, which then marks them saved, and the
events not yet published, pulled by the use case as before. A use case
works the same whether or not the project publishes events.

**The stored form is a contract.** A codec next to the repository
adapter gives each event an explicit type name and serialises the domain
record to JSON with a mapper of its own, so application-wide Jackson
settings cannot change how history is read. A test pins the stored JSON
of every event: a rename or a changed field fails the build instead of
making old events unreadable. Domain events stay framework-free records.

**Reads come from a view kept in the same transaction.** The table the
aggregate was stored in before stays, as its current-state view: a
projector next to the adapter updates it from the events just appended,
in the same transaction. Queries and the repository's finders read it;
the event store stays the source of truth, and the view can be rebuilt
from it.

**Not built, and said so in the skill:**

- **Snapshots.** Aggregates are kept small (`domain.md`), so their
  streams are short. A snapshot is an optimisation to add when a stream
  is measured to be too slow to replay.
- **Upcasting** old event versions; the contract test is the guard until
  then.
- **Asynchronous projections** that read the whole store by `position`.
- **Importing existing rows.** The skill converts an aggregate whose
  table holds no data that must be kept; turning stored state into a
  first event is left to the user.
- **The `modular-monolith` base.** The catalog supports `hexagonal`
  only. In a modular monolith the store would exist once in `shared`
  and each module would own its streams, as with the outbox (ADR 0010);
  it has not been built.

The add-on is **experimental**: it was built and tested once on a copy
of `java-hexagonal-orders` (the `Order` aggregate) and applied cold by
an agent following the skill. Later an agent built
`examples/java-hexagonal-checkout` with it from the skills alone, and CI
builds that example. It stays experimental while the gaps listed in the
ROADMAP remain.

## Consequences

- Converting an aggregate changes its domain class, its persistence
  adapter and their tests, and adds a migration. Use cases, ports,
  controllers and the query side do not change.
- `generate-aggregate`, `generate-use-case` and `generate-migration`
  know nothing about event-sourced aggregates: a new aggregate is
  generated as usual and converted with this skill afterwards.
- Every event of an event-sourced aggregate is stored even if it is
  never published, and its JSON shape can no longer change freely.
- The fingerprint for adoption is the `EventStore` and `StoredEvent`
  classes.

## Alternatives considered

- **An event-sourcing framework** (Axon, or a dedicated store such as
  EventStoreDB). Brings snapshots and upcasting, but also its own
  programming model, new infrastructure to run and a dependency the
  framework-free domain would have to accommodate. The goal here is a
  small mechanism the user can read in full.
- **A new repository port for event-sourced aggregates** (`load`,
  `append`). Makes the mechanism visible to use cases, which then change
  for a storage decision.
- **Serialising domain events without a codec.** Less code, but the
  stored contract would be whatever the class names and Jackson defaults
  happen to be.
- **Reading views by replaying streams.** No extra table, but every
  query and finder pays the replay, and finders such as "pending orders
  placed before" cannot be answered without reading every stream.
