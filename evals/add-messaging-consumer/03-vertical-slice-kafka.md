# add-messaging-consumer 03: a vertical slice feature that reacts to an event

## Starting state

A project scaffolded with `vertical-slice`, with `persistence` and
`rest-api` applied (like `examples/java-vertical-slice-inventory` before
`messaging-consumer`), and a feature `reservestock` that has only a
handler. Docker running.

## Prompt

> Reserve stock whenever orders-service publishes order-placed on Kafka.
> Their contract: topic orders.order-events, a CloudEvents envelope,
> type io.github.corobo.shop.orders.order-placed.v1, and a payload
> with `orderId` (uuid), `customerId` (uuid), `totalCents` (int64),
> `placedAt` (date-time) and `lines`, an array of `sku` (string),
> `quantity` (int32) and `unitPriceCents` (int64). We need `orderId` and
> the `sku` and `quantity` of each line.

## Expected result

The agent puts the envelope, the inbox and the retry configuration in
`shared.messaging`, and gives the feature its own listener with its own
consumer group.

## Checklist

- [ ] `horreo_manifest.py has-addon messaging-consumer` exits 0 with
      `broker = "kafka"` and `idempotency = "inbox"`.
- [ ] `Inbox`, `EventReader` and `InvalidEventException` are public
      classes in `shared.messaging`; a migration creates `inbox_event`.
- [ ] `ReserveStockListener` is in `features.reservestock`, and its group
      id is the application name followed by the feature.
- [ ] `asyncapi.yaml` describes the channel, the message and the
      dead-letter topic.
- [ ] `./mvnw -B verify` passes with no `WARN` line and one `ERROR` line
      for each dead letter, besides the one of
      `MessagingConfigurationTest`; the integration test
      sends the same event id twice, the second time with other data, and
      only the first reserves stock.
- [ ] An unreadable record ends in the dead-letter topic.
- [ ] A handler that uses `KafkaTemplate` makes `ArchitectureTest` fail.
