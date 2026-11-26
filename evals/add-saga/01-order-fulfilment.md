# add-saga 01: fulfil an order across inventory and payments

## Starting state

`examples/java-hexagonal-orders` (cqrs, persistence, rest-api, a Kafka
publisher with outbox, scheduled jobs) with `messaging-consumer` for
Kafka applied with nothing to consume. Docker running.

## Prompt

> When an order is placed, reserve the stock in inventory and then
> charge the payment. If the payment is declined, release the stock and
> cancel the order; if there is no stock, just cancel it.

## Expected result

The agent says the add-on is experimental, shows the steps as a table
(command, replies, next step, compensation) and asks for the command
and reply contracts. It adds an `OrderFulfilmentSaga` state machine in
the domain, one inbound port per participant, a listener that reads the
order, stock and payment topics, an outbox adapter for the commands and
a table with a version for the saga's state. Existing use cases are
unchanged.

## Checklist

- [ ] `git diff` shows no change to the existing use cases or ports.
- [ ] A unit test walks every path of the saga and a reply that does
      not fit the step.
- [ ] An adapter test refuses to save a saga loaded before another save.
- [ ] An integration test through Kafka sees `release-stock.v1` once
      after two declines sent as different messages, and the order
      `CANCELLED`.
- [ ] `horreo.toml` has `[addons.saga]`.
- [ ] `./mvnw -B verify` passes with no new `WARN` lines.
