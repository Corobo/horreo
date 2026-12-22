# 0024. "Create unless it exists" is one statement, decided by the database

Status: accepted

## Context

A reaction to an event often creates something once: "when an order is
placed, request its payment unless it has one". Events are delivered at
least once ([0006](0006-outbox-inbox-and-at-least-once-delivery.md)),
so the use case must leave a repeat without effect.

`generate-use-case` described that use case as "returns without
saving", and the examples wrote it as a check followed by a save:

```java
if (payments.findByOrder(orderId).isPresent()) {
    return;
}
payments.save(Payment.request(orderId, amountCents, clock.instant()));
```

That tolerates a repeat that arrives later. It does not tolerate two
deliveries at the same moment: both find nothing, both insert, and the
second breaks the key with a `DataIntegrityViolationException`. A test
with two threads on `RequestPaymentUseCase` of the modular monolith
example failed every time it was run, and so did the same test on
`PrepareShipmentUseCase` of the shipping example.

How much that hurts depends on who delivers:

- A listener of a module event (`@ApplicationModuleListener`) has no
  inbox, and nothing retries it while the application runs: the
  delivery that lost has failed.
- A broker listener has the inbox, whose own insert already makes two
  deliveries of the **same** event id take turns. Two different events
  about the same thing can still meet. The consumer retries the one
  that failed, and the retry should find the row; that path was not
  exercised.

The reference admitted the gap in a sentence ("only a `unique`
constraint closes that gap") and wrote the code anyway. A constraint
does not close it for this use case: it turns a silent duplicate into
the failure described above.

## Decision

**A use case that creates unless the thing exists makes one call, to a
repository method that inserts the row unless it is there.** It does
not look first.

```java
payments.saveIfAbsent(Payment.request(orderId, amountCents, clock.instant()));
```

**The method is one `insert … on conflict (<key>) do nothing`**, the
statement the inbox already uses. PostgreSQL makes the second of two
concurrent inserts of a key wait for the first transaction and then
insert nothing, so neither call fails and no exception has to be
caught. `<key>` is what "it exists" means for the use case: the primary
key, or the columns of a `unique` constraint. Naming it makes
PostgreSQL refuse the statement when the table has no such constraint,
instead of inserting duplicates.

**It answers whether it stored the row** (`boolean`), and the use case
returns nothing unless its caller needs to know. A use case that records
a domain event publishes it only when the answer is yes, in the same
transaction, so that a repeat, also a simultaneous one, announces the
thing once.

**Where the statement lives follows the base.** It is a native query of
the Spring Data repository, which every base has:

- `hexagonal`: the outbound port gains `saveIfAbsent(<Aggregate>)`; the
  persistence adapter implements it with the Spring Data repository's
  `insertIfAbsent(…)`; the in-memory fake uses `putIfAbsent`. The
  application and the domain see neither SQL nor JPA.
- `layered`: the service builds the model object, so that its rules
  run, and calls `insertIfAbsent(…)` of the repository interface.

**Child rows are written only by the call that stored the root**, after
the statement and in the same transaction. The other call waits for that
transaction to end and then stores nothing, so the aggregate has the
children of one call.

- `hexagonal`: the adapter's `saveIfAbsent` calls its own `save` when the
  statement stored the row. `save` reads that row and adds the children.
- `layered` and `vertical-slice`: a second native statement inserts each
  child. The model object cannot go to Spring Data's `save`: with a
  `@Version` that is still null it counts as new, and is inserted again.

**It is proven by a test that makes two calls at the same moment**
through the inbound port (or the service), each in its own transaction,
against the container database, twenty rounds in one test. That test
fails on the check-then-save form.

## Consequences

- The reaction is idempotent under concurrency, not only under
  repetition, with or without an inbox in front of it.
- The row is written by a statement that lists the columns, next to an
  entity that maps the same columns. A column added later has to be
  added in both places; the adapter's persistence test of the method
  compares the restored aggregate with the stored one and catches a
  column the statement forgot only when that column is `not null` or
  compared.
- An optional value is passed as `null`. With Hibernate 7.4.15 and
  PostgreSQL driver 42.7.14 no cast was needed for text, `integer`,
  `bigint`, `boolean`, `numeric`, `double precision`, `date`, `timestamp
  with time zone` and `uuid`. A `jsonb` column needs one, with a value
  too. If PostgreSQL refuses the type of a parameter, a cast in the
  statement gives it.
- An event-sourced aggregate is not covered, and the reference says so. A
  `@Version` field is, by the default of its column
  ([0029](0029-simultaneous-changes-are-detected-by-choice.md)).
- In `layered` and `vertical-slice` the columns of the children are listed
  in a statement too. In `hexagonal` they are not, and a versioned
  aggregate with children starts at version 1.
- The SQL is PostgreSQL's, the only database of the catalog.
- The model object is built on every call, also when nothing is stored.
  Its rules run on a repeat, and a repeat with invalid data fails as
  the first delivery would; so does a late repeat when a rule depends
  on the time.
- The check that **refuses** a duplicate (`<Aggregate>AlreadyExistsException`)
  is unchanged and keeps its gap: two requests can pass it together,
  and with a `unique` constraint the loser fails with a persistence
  exception instead of the rule's.
- Not changed, and with the same shape: the start of a saga in
  `add-saga`, which looks for the saga and then saves it, behind the
  inbox (two starts at the same moment were not tried; its reference
  now says so), and "load or create, then change"
  (`findById(…).orElseGet(…)`) in operations called over HTTP.

## Alternatives considered

- **Catch the duplicate-key exception and treat it as "already
  done".** In the adapter it does not work inside the use case's
  transaction: PostgreSQL aborts the transaction at the failed
  statement, so nothing after it can run and the commit fails, unless
  the insert gets a savepoint or a transaction of its own; and JPA may
  not send the insert until the commit, outside any `catch`. In the
  listener it would work, but every reaction would need it, the
  decision would sit in an inbound adapter, and the log would still
  carry the database error.
- **Keep the check and rely on a retry.** True for broker listeners,
  which retry; a module listener does not, and a failure that is
  expected should not be part of the normal path.
- **Lock before checking** (`select … for update`, an advisory lock).
  There is no row to lock before the first insert, and an advisory lock
  is one more thing to name and to hold for every key.
- **Go through the adapter's `save`.** It reads the row and then writes
  it: the same gap, one layer down. With an assigned id Spring Data's
  `save` merges, which also reads first.
- **`JdbcClient` in the adapter**, as the inbox and the projections do.
  Equivalent on `hexagonal`; on `layered` the service would need a
  second collaborator next to its repository. A query method of the
  repository is the same on both.
