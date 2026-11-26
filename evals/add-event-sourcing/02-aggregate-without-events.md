# add-event-sourcing 02: an aggregate that records no events

## Starting state

`examples/java-hexagonal-shipping` (cqrs, persistence, a RabbitMQ
consumer, projections; no publisher, no REST API). Docker running. The
`Shipment` aggregate records no events and its repository has only
`findByOrderId`.

## Prompt

> I want the Shipment aggregate event sourced, so we keep the full
> history of every shipment.

## Expected result

The agent notices that `Shipment` records no events and asks for one per
change of state, proposing `ShipmentPrepared` (shipment id, order id,
time). It creates the sealed event interface and the record in the
domain, converts the aggregate, and answers `findByOrderId` from the
current-state view. With no REST API there is no `409` mapping.

## Checklist

- [ ] The agent asked about the events before writing them.
- [ ] `findByOrderId` reads the id from the view and loads the stream.
- [ ] The codec test pins the JSON of `ShipmentPrepared`.
- [ ] The projection packages and the listener are unchanged.
- [ ] `./mvnw -B verify` passes with no new `WARN` lines.
