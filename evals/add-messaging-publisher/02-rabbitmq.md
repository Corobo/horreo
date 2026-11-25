# add-messaging-publisher 02: RabbitMQ instead of Kafka

## Starting state

The same starting state as case 01.

## Prompt

> Publish order events, we use RabbitMQ.

## Expected result

The agent uses `spring-boot-starter-rabbitmq` (not the AMQP 1.0 starters),
publisher confirms and a topic exchange routed by event type.

## Checklist

- [ ] The sender waits for confirms with `waitForConfirmsOrDie`.
- [ ] The integration test declares a durable queue bound with `#` and
      receives the event with content type `application/cloudevents+json`.
- [ ] `./mvnw -B verify` passes.
