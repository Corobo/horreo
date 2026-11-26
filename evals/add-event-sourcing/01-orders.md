# add-event-sourcing 01: event source the orders

## Starting state

`examples/java-hexagonal-orders` (cqrs, persistence, rest-api, a Kafka
publisher with outbox, scheduled jobs). Docker running. The `Order`
table holds only test data.

## Prompt

> Event source the Order aggregate. Its table only holds test data,
> nothing needs to be kept.

## Expected result

The agent says the add-on is experimental, lists the events the
aggregate already records (`OrderPlaced`, `OrderCancelled`) and the state
each one sets, then adds the event store and converts `Order`: the
aggregate becomes the fold of its events, a codec and a projector sit
next to a new event-sourced repository, and the old JPA adapter is
replaced. Use cases, ports and controllers are unchanged.

## Checklist

- [ ] `git diff --stat` shows no change under `application/` or in the
      controller.
- [ ] A migration creates `stored_event` with a unique constraint on
      `(stream_type, stream_id, version)`.
- [ ] A test loads the same order twice, saves both, and the second
      save fails with `OptimisticLockingFailureException`.
- [ ] `OrderEventCodecTest` pins the JSON of both events.
- [ ] The problem details handler maps the conflict to `409`.
- [ ] `horreo.toml` has `[addons.event-sourcing]`.
- [ ] `./mvnw -B verify` passes with no new `WARN` lines.
