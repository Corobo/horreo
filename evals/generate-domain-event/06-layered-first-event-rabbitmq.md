# generate-domain-event 06: first event of a service that publishes to RabbitMQ

## Starting state

The `java-layered-catalog` example with `add-messaging-publisher` applied
with RabbitMQ before any event exists (the result of
`add-messaging-publisher` case 05): `Destinations` is empty, there is no
`MessagingConfiguration`, and `asyncapi.yaml` has empty `channels` and
`operations`. Docker running.

## Prompt

> Other services need to know when the price of a product changes.

## Expected result

As case 04, with the service's exchange in the place of a topic: the
agent adds `EVENTS = "catalog.events"` to `Destinations`, creates
`MessagingConfiguration` with the `eventsExchange` bean, and
`ProductEvents` appends to `Destinations.EVENTS`.
`ProductEventsPublishingIntegrationTest` binds a queue of its own to the
exchange before the change and reads the message from it.

## Checklist

- [ ] There is no constant or channel named after the aggregate: one
      exchange and one `events` channel with a `publishEvents`
      operation serve the whole service.
- [ ] The test declares a durable queue bound with `#`, keeps the
      messages whose subject is the product id, and asserts the routing
      key (the event type), the content type
      `application/cloudevents+json` and the envelope.
- [ ] `Product` did not change, and only `changePrice` publishes.
- [ ] The build passes with no new `WARN` line and `horreo.toml` is
      unchanged.
