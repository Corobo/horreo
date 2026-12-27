# Add-on `messaging-consumer`

Events consumed from Kafka or RabbitMQ, each event id applied once even
though the broker delivers it at least once: the id of every processed
event is recorded in an inbox table in the same transaction as its
effect, so a redelivered event is skipped
([ADR 0006](../../adr/0006-outbox-inbox-and-at-least-once-delivery.md)).

```mermaid
flowchart TB
    broker[["Kafka topic or<br/>RabbitMQ queue"]]
    listener["Listener<br/>reads the envelope"]
    inbox{"Event id<br/>already in the inbox?"}
    skip(["Skip"])
    work["Use case or service<br/>+ insert into the inbox<br/>(one transaction)"]
    retry["Retries with back-off"]
    dlq[["Dead-letter topic<br/>or queue"]]
    broker --> listener --> inbox
    inbox -- yes --> skip
    inbox -- no --> work
    work -- fails --> retry
    work -- "database unreachable<br/>or disk full:<br/>wait and try again" --> listener
    retry -- still failing --> dlq
    listener -- "invalid envelope<br/>or payload" --> dlq
```

With Kafka, a message that is not a valid envelope or payload, or that
carries a value the domain refuses, goes to dead letters at once; with
RabbitMQ it is retried first, like any other failure. While the database
cannot be reached, or its disk is full, the events wait, without a limit
of retries. The listener never catches the exceptions of the use case:
doing so would mark the transaction rollback-only and lose the inbox
row.

## Where it lives

| Base | Listeners | Inbox and envelope |
|---|---|---|
| `hexagonal` | `<inbound adapters>.messaging`, calling inbound ports | `<adapters>.messaging` |
| `layered` | `messaging.listener`, calling one service method per event | `messaging` |
| `vertical-slice` | One `<Feature>Listener` per feature, each with its own consumer group or queue | `shared.messaging` |
| `modular-monolith` | As the base of each module (built with Kafka in a `layered`, a `vertical-slice` and a `hexagonal` module; not with RabbitMQ) | Once in `shared.messaging` |

Requires `persistence`, because the inbox is a table. A service created
with nothing to consume yet gets only the shared pieces; the first
listener comes from `generate-event-handler` (built with Kafka only, on
`hexagonal` and on `layered` with `cqrs`). On `vertical-slice` and
`layered` it can also come from `add-projections`, when it keeps a
projection; that was built with Kafka on both, and with RabbitMQ on
`vertical-slice`.

## More

- Skill: [add-messaging-consumer](../../../plugins/horreo/skills/add-messaging-consumer);
  new listeners come from [generate-event-handler](../../../plugins/horreo/skills/generate-event-handler)
- Examples: [java-hexagonal-shipping](../../../examples/java-hexagonal-shipping) (RabbitMQ),
  [java-vertical-slice-inventory](../../../examples/java-vertical-slice-inventory) (Kafka),
  [java-hexagonal-checkout](../../../examples/java-hexagonal-checkout) (Kafka, the saga's replies)
