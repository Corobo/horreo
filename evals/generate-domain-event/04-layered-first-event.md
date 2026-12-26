# generate-domain-event 04: first event of a model class in a layered project

## Starting state

The `java-layered-catalog` example with `add-messaging-publisher` applied
(Kafka, outbox) before any event exists: `Destinations` is empty,
`MessagingConfiguration` has only the bean `kafkaProducerListener`, with
its test, and `asyncapi.yaml` has empty `channels` and `operations`.
Docker running.

## Prompt

> Other services need to know when the price of a product changes.

## Expected result

The agent creates `ProductEvents` and `PriceChangedV1` in
`messaging.outbox`, a `PRODUCT_EVENTS` constant, the topic bean in the
`MessagingConfiguration` that is already there, `ClockConfiguration` in
`config`, and makes `ProductService.changePrice` call the publisher
inside its transaction.
It writes `ProductServiceTest` against the container database with the
publisher as a `@MockitoBean`, and
`ProductEventsPublishingIntegrationTest`, which reads the event from
Kafka.

## Checklist

- [ ] The event name, type string, payload and topic were shown and
      confirmed first.
- [ ] `Product` did not change: the time goes to the publisher only.
- [ ] `ProductService` takes `ProductEvents` and a `Clock`; only
      `changePrice` publishes.
- [ ] `asyncapi.yaml` has the channel, a `send` operation, the message,
      the envelope schema and a payload schema with every field of the
      record.
- [ ] The build passes with no new `WARN` line and `horreo.toml` is
      unchanged.
