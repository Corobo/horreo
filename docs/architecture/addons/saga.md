# Add-on `saga` (experimental)

A business process that spans several services, orchestrated by a state
machine in the service that owns it. The saga sends commands through the
outbox, reads the replies through the inbox, and sends compensations to
undo the earlier steps when a later one fails, a participant does not
answer in time, or somebody else cancels the aggregate
([ADR 0020](../../adr/0020-sagas-are-orchestrated-over-the-outbox-and-inbox.md)).

**Experimental:** `hexagonal` base with Kafka only. It was built on a
scratch copy of the orders example, and a different saga was built cold
by an agent following the skill, then used from scratch in
[java-hexagonal-checkout](../../../examples/java-hexagonal-checkout),
which CI builds. A script also built the current version, once more with
the `clean` naming and `cqrs`, and once more with the default naming and
without `cqrs`. The gaps that keep it experimental are in the
[roadmap](../../../ROADMAP.md).

```mermaid
stateDiagram-v2
    [*] --> RESERVING_STOCK: order-placed.v1 / send reserve-stock.v1
    RESERVING_STOCK --> CHARGING_PAYMENT: stock-reserved.v1 / send charge-payment.v1
    RESERVING_STOCK --> CANCELLED: stock-unavailable.v1, no answer / cancel the order
    CHARGING_PAYMENT --> COMPLETED: payment-charged.v1 / confirm the order
    CHARGING_PAYMENT --> CANCELLED: payment-declined.v1, no answer / send release-stock.v1, cancel the order
    RESERVING_STOCK --> CANCELLED: order-cancelled.v1
    CHARGING_PAYMENT --> CANCELLED: order-cancelled.v1 / send release-stock.v1
    COMPLETED --> CANCELLED: order-cancelled.v1 / send refund-payment.v1, release-stock.v1
    CANCELLED --> CANCELLED: late stock-reserved.v1 or payment-charged.v1 / send its compensation
    COMPLETED --> [*]
    CANCELLED --> [*]
```

The `OrderFulfilment` saga the skill builds: reserve stock in inventory,
then charge the payment and confirm the order; if something fails on the
way, undo what was done and cancel the order.

- The saga is a domain class with one method per reply. A reply that
  does not fit the current step is ignored, which also makes
  redelivered replies harmless.
- It starts by consuming the event that begins the process, even when
  this service published it, so the use case that started the process
  does not change.
- Replies carry the saga's id in the payload for correlation.
- Its state is one row with a version: two replies processed at once
  cannot both win; the loser is retried and then no longer fits.
- A cancelled saga remembers the step that had not been answered. If its
  success arrives later, it is compensated, once.
- Each step has a deadline. A job (`scheduled-jobs`) gives up on the
  sagas past it, each in its own transaction. Without that add-on the
  saga has no deadlines.
- A cancellation that meets the last reply is refused, or ends with
  everything undone. The aggregate needs a version for that, as new ones
  have ([ADR 0030](../../adr/0030-new-aggregates-refuse-simultaneous-changes.md)).

**Not built:** RabbitMQ, the `modular-monolith` base, the `onion` naming,
the `clean` naming without `cqrs`, a last step that cannot be undone in an
aggregate that can be cancelled. They are on the
[roadmap](../../../ROADMAP.md).

## More

- Skill: [add-saga](../../../plugins/horreo/skills/add-saga)
