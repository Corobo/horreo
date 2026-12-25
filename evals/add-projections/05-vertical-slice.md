# add-projections 05: a projection kept by a feature of a vertical-slice project

## Starting state

A copy of `examples/java-vertical-slice-inventory` (persistence,
rest-api and a Kafka consumer) with `cqrs` applied: the handlers renamed
`CountStockCommandHandler`, `GetStockQueryHandler` and
`ReserveStockCommandHandler`, the two rules appended and `[addons.cqrs]`
in the manifest. Docker running.

## Prompt

> Keep the payment status of each order from the order events we
> already read: order-paid sets the amount and the payment method,
> order-refunded sets the refund reason. The status is PAID or REFUNDED,
> following the newest event. One query by order id.

## Expected result

The agent puts the store, the change and the view in a `shared`
package of the projection, writes one feature that keeps it (its own
listener with its own consumer group, and a projector) and one feature
for the query.

## Checklist

- [ ] `horreo_manifest.py has-addon projections` exits 0.
- [ ] `PaymentStatusStore`, `PaymentStatusChange` and
      `PaymentStatusView` are public, in `shared.paymentstatus`.
- [ ] `features.trackpaymentstatus` has `TrackPaymentStatusListener`
      (`CONSUMER = "track-payment-status"`, group id
      `"${spring.application.name}." + CONSUMER`),
      `TrackPaymentStatusProjector`, its facts and its payload records.
      `ReserveStockListener` is unchanged.
- [ ] The query is `FindPaymentStatusQueryHandler`, in its own feature.
- [ ] The existing test of `OrderEventsConsumingIntegrationTest` counts
      the inbox rows of `reserve-stock`; a new test sends the refund
      before the payment and the payment twice, and finds `REFUNDED`
      with the amount, one row and one inbox row of
      `track-payment-status`. The test of the outage gets four failures
      more, because two consumer groups now read its event.
- [ ] `./mvnw -B verify` passes with no `WARN` line and one `ERROR` line
      for each dead letter, besides the one of
      `MessagingConfigurationTest`.
- [ ] A `…CommandHandler` that uses `PaymentStatusStore` makes
      `command_handlers_do_not_read_projections` fail; the projector
      does not make `every_handler_is_a_command_or_a_query` fail.
