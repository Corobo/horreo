# add-messaging-consumer 03: a vertical slice feature that reacts to an event

## Starting state

A project scaffolded with `vertical-slice`, with `persistence` and
`rest-api` applied (like `examples/java-vertical-slice-inventory` before
`messaging-consumer`), and a feature `reservestock` that has only a
handler. Docker running.

## Prompt

> Reserve stock whenever orders-service publishes order-placed on Kafka.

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
- [ ] `./mvnw -B verify` passes with no warnings; the integration test
      sends the same event twice and the stock is reserved once.
- [ ] An unreadable record ends in the dead-letter topic.
- [ ] A handler that uses `KafkaTemplate` makes `ArchitectureTest` fail.
