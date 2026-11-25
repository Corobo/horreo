# add-messaging-consumer 01: react to order events from RabbitMQ

## Starting state

`examples/java-hexagonal-shipping` with cqrs and persistence, a
`PrepareShipmentUseCase` port, and no consumer. Docker running.

## Prompt

> When an order is placed in orders-service, prepare its shipment. They
> publish on RabbitMQ, exchange orders.events.

## Expected result

The agent adds the inbox, the listener on a queue of its own with a
dead-letter exchange and queue, listener retries, the Jackson starter if
there is no web starter, and an integration test.

## Checklist

- [ ] Sending the same envelope twice prepares one shipment and stores one
      inbox row.
- [ ] An unreadable message ends in `shipping.order-events.dlq`.
- [ ] The listener depends on the inbound port, not on the use case class.
- [ ] `./mvnw -B verify` passes with no warnings.
