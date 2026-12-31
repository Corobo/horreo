# checkout-service

Checkouts of the shop, built on the `hexagonal` base (ports and
adapters) with the `cqrs`, `persistence`, `rest-api`,
`messaging-publisher` and `messaging-consumer` (Kafka, outbox and
inbox) add-ons, and the two experimental ones: `event-sourcing` and
`saga`. Everything, the domain included, was produced by an agent that
had only copies of the horreo skill folders and three requests, applied
cold: `scaffold-project`, the generators for the aggregate, its use
cases, endpoints and events, then `add-event-sourcing` and `add-saga`.

| Piece | Where |
|---|---|
| Manifest | [`horreo.toml`](horreo.toml) |
| Aggregate, its events and the saga's state machine | `domain` |
| Command ports and use cases | `application.port.in.command`, `application.usecase.command` |
| HTTP contract | [`src/main/resources/openapi.yaml`](src/main/resources/openapi.yaml) |
| Event and command contract | [`src/main/resources/asyncapi.yaml`](src/main/resources/asyncapi.yaml) |
| Event store | `infrastructure.adapter.out.eventstore` |
| Repository over the store, projector of the view, saga state | `infrastructure.adapter.out.persistence` |
| Outbox, relay and Kafka sender | `infrastructure.adapter.out.messaging` |
| Inbox and the saga's listener | `infrastructure.adapter.in.messaging` |
| Wiring and transaction boundaries | `infrastructure.config` |
| Architecture rules | `src/test/java/.../ArchitectureTest.java` |

What happens when a checkout is placed:

1. `POST /checkouts` reaches `CheckoutController`, which calls
   `PlaceCheckoutUseCase`. In one transaction the `CheckoutPlaced` event
   is appended to `stored_event`, the `checkout` view is updated and the
   event is written to the outbox.
2. The relay sends it to `checkout.checkout-events`. The saga's listener
   reads it back through the inbox and starts `CheckoutFulfilmentSaga`,
   which sends `reserve-stock.v1` to the inventory service.
3. `stock-reserved.v1` makes it send `charge-payment.v1` to the payments
   service; `payment-charged.v1` completes it.
4. `stock-unavailable.v1` cancels the checkout. `payment-declined.v1`
   sends `release-stock.v1` first, then cancels it.

The inventory and payments services do not exist in this repository:
the tests play their part by reading the command topics and publishing
the replies. The add-ons are experimental; their known gaps (no
snapshots or upcasting, for example) are in the
[roadmap](../../ROADMAP.md). This saga was generated before `add-saga`
had deadlines and cancellations, so it has no timeouts and does not
notice a checkout cancelled over HTTP while it runs.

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
