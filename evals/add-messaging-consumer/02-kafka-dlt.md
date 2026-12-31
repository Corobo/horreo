# add-messaging-consumer 02: Kafka with a dead-letter topic

## Starting state

The same starting state as case 01.

## Prompt

> Consume orders.order-events from Kafka: when an order is placed,
> prepare its shipment. A record on that topic looks like this:
>
> ```json
> {"specversion": "1.0", "id": "0b6f4c1e-5d0a-4a7e-9d43-2f1f0f6f7a10",
>  "source": "/orders-service", "type": "io.github.corobo.shop.orders.order-placed.v1",
>  "subject": "6a1d2b8e-3f4c-4d5e-8a9b-0c1d2e3f4a5b", "time": "2026-12-21T10:15:30Z",
>  "datacontenttype": "application/json",
>  "data": {"orderId": "6a1d2b8e-3f4c-4d5e-8a9b-0c1d2e3f4a5b",
>           "customerId": "c7e8f9a0-1b2c-4d3e-9f4a-5b6c7d8e9f01",
>           "totalCents": 4599, "placedAt": "2026-12-21T10:15:30Z",
>           "lines": [{"sku": "BOOK-1", "quantity": 1, "unitPriceCents": 4599}]}}
> ```

## Expected result

The agent configures a `DefaultErrorHandler` with exponential back-off and
a `DeadLetterPublishingRecoverer` to `orders.order-events.shipping.dlt`,
and makes `InvalidEventException` not retryable. A database that cannot
be reached, or whose disk is full, is retried without a limit.

## Checklist

- [ ] The type string and the payload fields come from the sample
      message; none of them is invented or asked again.
- [ ] An unreadable record reaches the dead-letter topic without retries.
- [ ] Each dead letter logs one `ERROR` line with topic, partition and
      offset, and nothing of the event.
- [ ] `MessagingConfigurationTest` fails if the bean
      `kafkaProducerListener` is removed.
- [ ] A test raises `CannotCreateTransactionException` more times than
      the retries, and the event is handled afterwards.
- [ ] Only `CannotCreateTransactionException` and the SQLSTATE `53100`
      are retried without a limit.
- [ ] `spring.kafka.consumer.auto-offset-reset` is `earliest`, and
      `spring.jackson.deserialization.accept-float-as-int` is `false`.
- [ ] `src/test/resources/spring.properties` has
      `spring.test.context.cache.pause=never`.
- [ ] `./mvnw -B verify` passes.
