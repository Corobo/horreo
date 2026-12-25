# shipping-service

Shipments of the shop, built on the `hexagonal` base (ports and adapters)
with the `cqrs`, `persistence`, `messaging-consumer` (RabbitMQ) and
`projections` add-ons. It was scaffolded with `scaffold-project`; the
domain model, ports and use cases were written by hand and everything
else was produced by following the horreo skills.

| Piece | Where |
|---|---|
| Manifest | [`horreo.toml`](horreo.toml) |
| Shipment aggregate | `domain` |
| Command, query and projection ports | `application.port.in.*` |
| Handlers | `application.usecase.*` |
| Event contract | [`src/main/resources/asyncapi.yaml`](src/main/resources/asyncapi.yaml) |
| Listener, inbox and payloads | `infrastructure.adapter.in.messaging` |
| Shipment storage and order summary projection | `infrastructure.adapter.out.persistence` |
| RabbitMQ topology, wiring and transactions | `infrastructure.config` |
| Architecture rules | `src/test/java/.../ArchitectureTest.java` |

What happens with an order event from orders-service:

1. It arrives on the queue `shipping.order-events`, bound to the exchange
   `orders.events`.
2. `OrderEventsListener` reads the CloudEvents envelope and, in one
   transaction, records the event id in the inbox (a redelivery stops
   here) and calls the ports: `order-placed.v1` prepares a shipment and
   feeds the order summary, `order-cancelled.v1` marks it as cancelled.
3. The order summary is updated with one upsert that never moves its
   status back, so events may arrive out of order.
4. A message that still fails after the retries goes to
   `shipping.order-events.dlq`, unless the database cannot be reached:
   then it waits until it is back.

## Build and test

Requires JDK 25 and a container runtime (the tests start PostgreSQL and
RabbitMQ). Maven is provided by the wrapper.

```bash
./mvnw verify
```
