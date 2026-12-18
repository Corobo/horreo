# Add-on `messaging-publisher`

Integration events published to Kafka or RabbitMQ without ever losing
one: the event is written to an outbox table in the same transaction as
the change that caused it, and a scheduled relay sends it to the broker
afterwards. Delivery is at least once
([ADR 0006](../../adr/0006-outbox-inbox-and-at-least-once-delivery.md)).

```mermaid
sequenceDiagram
    participant UC as Use case
    participant DB as PostgreSQL
    participant Relay as Outbox relay
    participant Broker as Kafka or RabbitMQ
    UC->>DB: save the aggregate
    UC->>DB: append the event to the outbox
    Note over UC,DB: one transaction
    loop every second, on one instance (ShedLock)
        Relay->>DB: read a batch of unsent events
        Relay->>Broker: send each one
        Relay->>DB: mark each one published once the broker acknowledges it
    end
```

Every event travels in the same envelope, compatible with CloudEvents
1.0 (`id`, `source`, `type`, `specversion`, `time`, `subject`) with a
versioned payload, whatever the broker
([ADR 0007](../../adr/0007-cloudevents-envelope.md)). On Kafka the key
is the subject, so events of one aggregate stay in order; on RabbitMQ
the routing key is the type. An AsyncAPI document describes what the
service publishes.

## Where it lives

| Base | Outbox, relay and sender | Event publishers |
|---|---|---|
| `hexagonal` | `<outbound adapters>.messaging` | An adapter behind an outbound port, so use cases never see the broker |
| `layered` | `messaging` and `messaging.outbox` | One component per model class, called from `@Transactional` service methods |
| `vertical-slice` | `shared.messaging` | In the feature, or in `shared.<concept>` when several features publish the event |
| `modular-monolith` | Once in `shared.messaging`, for every module | As the base of each module |

A rule appended to `ArchitectureTest` keeps the broker APIs inside the
messaging package and the configuration.

## More

- Skill: [add-messaging-publisher](../../../plugins/horreo/skills/add-messaging-publisher);
  new events come from [generate-domain-event](../../../plugins/horreo/skills/generate-domain-event)
- Names, envelope and topics: [java/messaging.md](../../../shared/references/java/messaging.md)
- Examples: [java-hexagonal-orders](../../../examples/java-hexagonal-orders) (Kafka),
  [java-hexagonal-checkout](../../../examples/java-hexagonal-checkout) (Kafka)
