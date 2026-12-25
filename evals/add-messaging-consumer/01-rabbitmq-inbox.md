# add-messaging-consumer 01: react to order events from RabbitMQ

## Starting state

`examples/java-hexagonal-shipping` with cqrs and persistence, a
`PrepareShipmentUseCase` port, and no consumer. Docker running.

## Prompt

> When an order is placed in orders-service, prepare its shipment. Their
> contract: RabbitMQ exchange orders.events, a CloudEvents envelope,
> type io.github.corobo.shop.orders.order-placed.v1, and a payload
> with `orderId` (uuid), `customerId` (uuid), `totalCents` (int64),
> `placedAt` (date-time) and `lines`, of which we only need `orderId`.

## Expected result

The agent adds the inbox, the listener on a queue of its own with a
dead-letter exchange and queue, listener retries, the Jackson starter if
there is no web starter, and an integration test.

## Checklist

- [ ] The exchange, the type string and the field come from the contract
      in the prompt; none of them is asked again.
- [ ] The integration test sends an event id twice, the second time with
      another order: only the first order gets a shipment, and there is
      one inbox row. It fails if the listener ignores what the inbox
      answers.
- [ ] An event with `"data": null` is an `InvalidEventException`, and
      `EventReaderTest` covers it.
- [ ] `InvalidEventException` has no cause and its message does not quote
      the event; `EventReaderTest` covers it.
- [ ] An unreadable message ends in `shipping.order-events.dlq`.
- [ ] The listener depends on the inbound port, not on the use case class.
- [ ] While the database cannot be reached a message goes back to the
      queue, and a test shows that it is handled afterwards. A full disk
      (`53100`) counts as the same outage; no other SQLSTATE does.
- [ ] `./mvnw -B verify` passes; its only `WARN` lines are the ones
      Spring AMQP logs for the dead letter and the outage.
