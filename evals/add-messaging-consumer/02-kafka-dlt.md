# add-messaging-consumer 02: Kafka with a dead-letter topic

## Starting state

The same starting state as case 01.

## Prompt

> Consume orders.order-events from Kafka.

## Expected result

The agent configures a `DefaultErrorHandler` with exponential back-off and
a `DeadLetterPublishingRecoverer` to `orders.order-events.shipping.dlt`,
and makes `InvalidEventException` not retryable.

## Checklist

- [ ] An unreadable record reaches the dead-letter topic without retries.
- [ ] `spring.kafka.consumer.auto-offset-reset` is `earliest`.
- [ ] `./mvnw -B verify` passes.
