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

## Expected result

The agent writes `PaymentEventsListener` and `PaymentFailedV1` in the
inbound messaging adapter, and the pieces the add-on left out: the
constants of `Destinations`, the dead-letter topic, the Kafka container
and the source topic of the tests, and Awaitility.

## Checklist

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
- [ ] `./mvnw -B verify` passes with no `WARN` line; `horreo.toml` is
      unchanged.
