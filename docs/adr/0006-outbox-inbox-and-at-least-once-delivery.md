# 0006. Transactional outbox, inbox and at-least-once delivery

Status: accepted

## Context

A service that changes its state and publishes an event has two resources
to update: its database and the broker. Without a distributed transaction
one of them can succeed while the other fails, and the service either
loses the event or announces a change that never happened.

On the receiving side, every broker redelivers messages: after a consumer
crash, a rebalance, a retry or a relay that published twice. A consumer
that is not idempotent applies the same event more than once.

## Decision

Delivery is **at-least-once**, made safe by an outbox on the publishing
side and an inbox on the consuming side.

**Publisher (`messaging-publisher`).**

- The outbound port is implemented by an adapter that maps the domain
  event to its integration event, wraps it in the envelope of
  [0007](0007-cloudevents-envelope.md) and inserts a row into an
  `outbox_event` table. It runs inside the transaction of the use case, so
  the row exists only if the state change was committed.
- A relay reads unpublished rows in insertion order (a number the
  database gives each row, not a time, since the clocks of two instances
  may differ), sends them to the broker, waits for the broker's acknowledgement and marks them as
  published. It runs on a fixed delay, guarded by a ShedLock lock so that
  only one instance relays at a time.
- A row that fails to send stays unpublished and is retried on the next
  run, which is what makes delivery at-least-once.
- Published rows are deleted by the relay after a retention period.

**Consumer (`messaging-consumer`).**

- The inbound adapter records the event id and the consumer name in an
  `inbox_event` table and calls the inbound port, both in one
  transaction. If the id is already there the message is acknowledged and
  skipped.
- Failures are retried a bounded number of times with back-off. A message
  that still fails, or that cannot be parsed, goes to a dead-letter topic
  (Kafka) or dead-letter queue (RabbitMQ) and is not retried again.
- While the database cannot be reached, or its disk is full, no event
  can be processed, so those two failures have no limit of retries: the
  event waits, and those behind it, instead of ending in the dead
  letters. No other failure of the database waits: the event itself may
  cause it, and would then hold back every event behind it for ever.

Because the inbox is a table, **`messaging-consumer` requires
`persistence`** in the catalog. The original catalog listed no
requirement; the only idempotency strategy offered is `inbox`, and it
cannot work without a database.

## Consequences

- No event is lost and no event is applied twice, as long as consumers
  use the inbox.
- Events are published with a delay of up to one relay interval. The
  default is one second.
- Per-aggregate order is kept on Kafka by using the aggregate id as the
  record key. Consumers must still tolerate out-of-order events across
  aggregates and after retries; the `projections` add-on shows how.
- Two more tables per service, and the relay's lock table. ShedLock is
  shared with `scheduled-jobs`: whichever add-on comes first creates it.

## Alternatives considered

- **Publishing after commit** (for example with
  `@TransactionalEventListener`). Simple, but an event is lost if the
  process stops between the commit and the send.
- **Change data capture** (Debezium reading the outbox from the database
  log). Lower latency and no polling, but it needs Kafka Connect and more
  infrastructure than a service template should impose. It can replace
  the relay later without changing the outbox table.
- **Exactly-once semantics of Kafka transactions.** They cover
  Kafka-to-Kafka flows, not a database write followed by a send, and do
  not exist on RabbitMQ.
