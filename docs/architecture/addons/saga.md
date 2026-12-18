# Add-on `saga` (experimental)

A business process that spans several services, orchestrated by a state
machine in the service that owns it. The saga sends commands through the
outbox, reads the replies through the inbox, and sends compensations to
undo the earlier steps when a later one fails
([ADR 0020](../../adr/0020-sagas-are-orchestrated-over-the-outbox-and-inbox.md)).

**Experimental:** `hexagonal` base with Kafka only. It was built on a
scratch copy of the orders example, and a different saga was built cold
by an agent following the skill, then used from scratch in
[java-hexagonal-checkout](../../../examples/java-hexagonal-checkout),
which CI builds. The gaps that keep it experimental are in the
[roadmap](../../../ROADMAP.md).

```mermaid
stateDiagram-v2
    [*] --> RESERVING_STOCK: order-placed.v1 / send reserve-stock.v1
    RESERVING_STOCK --> CHARGING_PAYMENT: stock-reserved.v1 / send charge-payment.v1
    RESERVING_STOCK --> CANCELLED: stock-unavailable.v1 / cancel the order
    CHARGING_PAYMENT --> COMPLETED: payment-charged.v1
    CHARGING_PAYMENT --> CANCELLED: payment-declined.v1 / send release-stock.v1, cancel the order
    COMPLETED --> [*]
    CANCELLED --> [*]
```

The `OrderFulfilment` saga the skill builds: reserve stock in inventory,
then charge the payment; if the payment is declined, release the stock
and cancel the order.

- The saga is a domain class with one method per reply. A reply that
  does not fit the current step is ignored, which also makes
  redelivered replies harmless.
- It starts by consuming the event that begins the process, even when
  this service published it, so the use case that started the process
  does not change.
- Replies carry the saga's id in the payload for correlation.
- Its state is one row with a version: two replies processed at once
  cannot both win; the loser is retried and then no longer fits.

**Not built:** RabbitMQ, timeouts, a success outcome that changes the
aggregate, changes to the aggregate while the saga runs, the
`modular-monolith` base. They are on the
[roadmap](../../../ROADMAP.md).

## More

- Skill: [add-saga](../../../plugins/horreo/skills/add-saga)
