# add-messaging-publisher 01: order events to Kafka

## Starting state

`examples/java-hexagonal-orders` before `messaging-publisher`: the `Order`
aggregate records `OrderPlaced` and `OrderCancelled`. Docker running.

## Prompt

> Publish order events to Kafka.

## Expected result

The agent asks for nothing but the payloads, adds ShedLock, the outbox
table and relay, the Kafka sender and topic, an `OrderEventPublisher` port
called by the command handlers, and the AsyncAPI document.

## Checklist

- [ ] The publisher's `has-addon` succeeds with `broker = "kafka"` and
      `outbox = true`.
- [ ] Command handlers call the port after `save`, and their tests assert
      the events with a fake.
- [ ] `OrderEventsPublishingIntegrationTest` reads `order-placed.v1` and
      `order-cancelled.v1` from the topic, in that order, with the order
      id as key.
- [ ] `OutboxIntegrationTest` fails if `Outbox.append` runs in
      `REQUIRES_NEW`.
- [ ] No `@SpringBootTest` of the project has properties of its own for
      the publishing test.
- [ ] The `WARN` of the relay names the id and the type of the event that
      cannot be sent, and says that the later ones wait.
- [ ] `MessagingConfigurationTest` fails if the bean
      `kafkaProducerListener` is removed.
- [ ] `src/main/resources/asyncapi.yaml` is AsyncAPI 3.1.0 and lists both
      messages.
- [ ] No class outside the messaging adapters and the configuration
      imports Kafka.
