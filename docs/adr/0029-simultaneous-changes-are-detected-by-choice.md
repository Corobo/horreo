# 0029. Simultaneous changes of an aggregate are detected by choice

Status: accepted. [ADR 0030](0030-new-aggregates-refuse-simultaneous-changes.md)
changes the default: a new aggregate has the version unless the user asks
to leave it out.

## Context

A generated command loads an aggregate, changes it and saves it in one
transaction. Two of them can load the same row at the same moment. Each
one checks its rules against what it read and writes the whole row, so
both succeed and the first change disappears without an error.

Measured on two projects written with the skills, 20 rounds each: four
simultaneous cancellations of one order were all accepted, and four
`order-cancelled` events were sent; a rename and a change of price of
one product both succeeded, and one of the two was always lost.

## Decision

**A version column, managed by JPA.** The class mapped with JPA has a
`@Version` field and its table a `version bigint not null default 0`.
The second commit fails with Spring's
`OptimisticLockingFailureException`. The domain model of `hexagonal`
does not know the version: the adapter reads and writes the entity in
the transaction of the use case, so the persistence context already has
it.

**`generate-aggregate` asks, recommends it, and does not add it by
default**, so that a request that says nothing gets what it got before.
`generate-migration` adds it to an aggregate that exists.

**The conflict is a `409` in the API.** `generate-endpoint` lists it in
the operations that change the aggregate and maps the exception once. A
consumer of the broker retries the message, and a job does the work on
its next run. In a modular monolith a listener of another module's event
has no retry: the event stays pending until the application restarts or a
job resubmits it.

## Consequences

- With the version, one of the four cancellations is accepted, three
  answer `409`, and one event is sent.
- Projects and aggregates already generated do not change.
- The check covers one transaction. A client that decides on data it read
  earlier is not protected: that needs the version in the contract
  (an `ETag` and `If-Match`), which nobody has asked for.
- In `hexagonal`, an aggregate with child rows raises the version on every
  save, also when nothing changed, because the adapter writes them again.
- Where the model class is the entity, `save` of a new object whose id
  exists fails on the primary key; without a version it overwrites the
  stored one.
- A command that changes many aggregates in one transaction is undone as
  a whole by one conflict.

## Alternatives considered

- **On by default**: better for a new project, and a change of what the
  skills generate for everybody. It can be decided later without breaking
  anything.
- **A pessimistic lock** (`select … for update`): no conflict to answer,
  but every finder needs to know whether its caller will write, and
  requests wait for each other.
- **The version in the domain model**: the aggregate would carry a
  detail of its storage.
- **Conditions in the `update`** for each rule: precise, and one
  statement by hand per operation.
