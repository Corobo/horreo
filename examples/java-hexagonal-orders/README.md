# orders-service

Orders of the shop, built on the `hexagonal` base (ports and adapters)
with the `cqrs`, `persistence`, `rest-api`, `messaging-publisher` (Kafka)
and `scheduled-jobs` add-ons. The domain model, ports and use cases were
written by hand; everything else was produced by following the horreo
skills.

| Piece | Where |
|---|---|
| Manifest | [`horreo.toml`](horreo.toml) |
| Aggregate, value objects, domain events | `domain` |
| Command and query ports | `application.port.in.command`, `application.port.in.query` |
| Command and query handlers | `application.usecase.command`, `application.usecase.query` |
| HTTP contract | [`src/main/resources/openapi.yaml`](src/main/resources/openapi.yaml) |
| Event contract | [`src/main/resources/asyncapi.yaml`](src/main/resources/asyncapi.yaml) |
| REST, scheduling, persistence and messaging adapters | `infrastructure.adapter.*` |
| Wiring and transaction boundaries | `infrastructure.config` |
| Architecture rules | `src/test/java/.../ArchitectureTest.java` |

What happens when an order is placed:

1. `POST /orders` reaches `OrderController`, which calls `PlaceOrderUseCase`.
2. In one transaction the use case stores the order and hands its
   `OrderPlaced` event to `OrderEventPublisher`, whose adapter writes it
   to the `outbox_event` table in a CloudEvents envelope.
3. `OutboxRelay`, guarded by ShedLock, sends it to the Kafka topic
   `orders.order-events` with the order id as key.

Orders still pending after the payment window are cancelled by
`ExpirePendingOrdersJob`, each in its own transaction, and `OrderCancelled`
is published the same way.

## Build and test

Requires JDK 25 and a container runtime (the tests start PostgreSQL and
Kafka). Maven is provided by the wrapper.

```bash
./mvnw verify
```

## Run

Starts the service with PostgreSQL and Kafka in containers:

```bash
./mvnw spring-boot:test-run
```
