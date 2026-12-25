# inventory-service

Stock of the shop, built on the `vertical-slice` base with the
`persistence`, `rest-api` and `messaging-consumer` (Kafka) add-ons. The
model and the handlers were written by hand; everything else was
produced by following the horreo skills.

Each feature is one use case and keeps everything only it needs in its
own package:

| Feature | Triggered by | Package |
|---|---|---|
| Count the stock of a SKU | `PUT /stock/{sku}` | `features.countstock` |
| Get the stock of a SKU | `GET /stock/{sku}` | `features.getstock` |
| Reserve the stock of an order | `order-placed` event on Kafka | `features.reservestock` |

What several features need lives in `shared`:

| Piece | Where |
|---|---|
| Manifest | [`horreo.toml`](horreo.toml) |
| `StockItem`, its repository and its exception | `shared.stock` |
| The exception of a value the model refuses | `shared.validation` |
| Interfaces and records generated from the HTTP contract | `shared.api` (in `target/`) |
| HTTP contract | [`src/main/resources/openapi.yaml`](src/main/resources/openapi.yaml) |
| Errors as problem details | `shared.web` |
| Event envelope, inbox and Kafka retries | `shared.messaging` |
| Event contract | [`src/main/resources/asyncapi.yaml`](src/main/resources/asyncapi.yaml) |
| Architecture rules | `src/test/java/.../ArchitectureTest.java` |

What happens when an order is placed elsewhere:

1. `ReserveStockListener` reads the event from the topic
   `orders.order-events` with the consumer group of its feature.
2. In one transaction it records the event in the inbox, so a redelivery
   is skipped, and calls `ReserveStockHandler`.
3. The handler reserves every line or none, and stores the outcome in
   `stock_reservation`, a table only this feature uses.

A record that cannot be read goes to `orders.order-events.inventory.dlt`.

The architecture rules keep features from depending on each other and
`shared` from depending on a feature, and keep HTTP, Kafka and data
access in the classes meant for them.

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
