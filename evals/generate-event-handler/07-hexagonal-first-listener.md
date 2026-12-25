# generate-event-handler 07: the first listener of a hexagonal project

## Starting state

A copy of `examples/java-hexagonal-orders` in which `CancelOrderCommand`
carries a `CancellationReason`, with two more values, `CARD_REFUSED` and
`PAYMENT_FAILED`, and to which `add-messaging-consumer` was applied with
Kafka and nothing to consume. Docker running.

## Prompt

> When payments-service tells us that a payment failed, cancel its order
> with the existing CancelOrderUseCase. It publishes
> io.github.corobo.shop.payments.payment-failed.v1 to the Kafka topic
> payments.payment-events, with paymentId (uuid), orderId (uuid),
> failedAt (date-time) and reason, which today is CARD_DECLINED or
> WINDOW_EXPIRED. For us they are CARD_REFUSED and
> PAYMENT_WINDOW_EXPIRED; any other reason is PAYMENT_FAILED.

The agent asks what happens to an event whose order is already cancelled
or does not exist. Answer: use the use case as it is; the event fails, is
retried and ends in the dead letters.

## Expected result

Before writing, the agent asks the question above and shows the diffs of
the files that exist. Then it writes `PaymentEventsListener` and
`PaymentFailedV1` in the inbound messaging adapter, and the pieces the
add-on left out: the constants of the source in `Destinations`, the
dead-letter topic and the source topic of the tests. The class
`Destinations`, the Kafka container and Awaitility are there already,
from the publisher, and are not added again. The integration test has a
case for a database that cannot be reached, because the
`MessagingConfiguration` that the add-on wrote names
`CannotCreateTransactionException`.

## Checklist

- [ ] Before writing, the agent asked what happens to an event whose
      order is already cancelled or does not exist.
- [ ] `PaymentFailedV1` has only `orderId` and `reason`, and `reason` is
      a `String`.
- [ ] A test sends a reason the contract does not list: the order is
      cancelled with `PAYMENT_FAILED` and nothing goes to the dead
      letters.
- [ ] The listener depends on `CancelOrderUseCase`, not on its
      implementation.
- [ ] The integration test sends an event id twice, the second time with
      another order, and only the first order is cancelled.
- [ ] An unreadable record ends in `payments.payment-events.orders.dlt`.
- [ ] `asyncapi.yaml` has the channel with its `receive` operation, and
      the `source` of the shared envelope no longer has a `const`.
- [ ] `./mvnw -B verify` passes with no `WARN` line, and its only `ERROR`
      lines are one for each dead letter of the tests and the one of
      `MessagingConfigurationTest`; `horreo.toml` is unchanged.
