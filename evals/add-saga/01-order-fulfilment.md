# add-saga 01: fulfil an order across inventory and payments

## Starting state

`examples/java-hexagonal-orders` (cqrs, persistence, rest-api, a Kafka
publisher with outbox, scheduled jobs) with `messaging-consumer` for
Kafka applied with nothing to consume. Docker running.

## Prompt

> When an order is placed, reserve the stock in inventory and then
> charge the payment. If the payment is declined, release the stock and
> cancel the order; if there is no stock, just cancel it. When the
> payment goes through, the order is confirmed. Customers may cancel an
> order at any time. Give inventory 5 minutes to answer and payments 15.

## Expected result

The agent says the add-on is experimental, shows the steps as a table
(command, replies, next step, deadline, compensation, the one of the
last step included) and asks for the command and reply contracts. It
says that the order has no version and offers `generate-migration` for
it. It adds an `OrderFulfilmentSaga` state machine in the domain, one
inbound port per participant and one for the cancellation of the order,
a listener that reads the order, stock and payment topics, an outbox
adapter for the commands, a table with a version for the saga's state
and a job for the deadlines. `Order` gains `confirm` and its event.
Existing use cases are unchanged.

## Checklist

- [ ] `git diff` shows no change to the existing use cases or ports.
- [ ] A unit test walks every path of the saga and a reply that does
      not fit the step.
- [ ] The same test sees `release-stock` once for stock reserved after
      the cancellation, and `refund-payment` once for a payment charged
      after it or after the deadline.
- [ ] An adapter test refuses to save a saga loaded before another save.
- [ ] An integration test through Kafka sees `release-stock.v1` once
      after two declines sent as different messages, and the order
      `CANCELLED`.
- [ ] An integration test cancels the order during the last reply and
      ends with the stock released and the payment refunded.
- [ ] The test of the job goes on after one saga that fails.
- [ ] The test of the job ends the run when no transaction can start.
- [ ] A new migration lets the database store the confirmed status.
- [ ] `asyncapi.yaml` is valid, and the `source` of its envelope has no
      `const`.
- [ ] `horreo.toml` has `[addons.saga]`.
- [ ] `./mvnw -B verify` passes with no new `WARN` lines.
