# generate-domain-event 01: second event of an aggregate that already publishes

## Starting state

The `java-hexagonal-orders` example (Kafka, outbox) with `OrderPlaced` and
`OrderCancelled`. Docker running.

## Prompt

> Publish an event when an order's payment window expires.

## Expected result

The agent adds a domain event record to the `permits` clause of
`OrderEvent`, records it in the aggregate, adds `…V1` and one `case` to
`OrderEventsOutboxAdapter`, extends `asyncapi.yaml` and the publishing
integration test.

## Checklist

- [ ] The event name, type string and payload were shown and confirmed
      first.
- [ ] No existing payload record or AsyncAPI schema changed: the `enum`
      of `reason` and the `const` of the envelope's `source` are still
      in `asyncapi.yaml`.
- [ ] The adapter's `switch` has no `default`.
- [ ] The integration test reads the new type from Kafka in the envelope.
- [ ] `OrderEventPublisher`, its fake and the bean methods were reused, not
      duplicated.
