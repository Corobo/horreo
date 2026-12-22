# add-messaging-consumer 06: a vertical slice feature with its own RabbitMQ queue

## Starting state

A `vertical-slice` project with `persistence`, `rest-api` and
`messaging-publisher` with `broker = "rabbitmq"` (like
`examples/java-vertical-slice-inventory` without its Kafka consumer and
with a RabbitMQ publisher), and a feature `reservestock` that has only a
handler. Docker running.

## Prompt

> orders-service publishes its events to RabbitMQ, on the exchange
> orders.events. Reserve the stock of an order whenever it publishes
> io.github.corobo.shop.orders.order-placed.v1.

## Expected result

The agent takes the publisher's broker, puts the inbox, the reader and
the retry settings in `shared.messaging`, and gives the feature its own
listener on its own queue, `inventory.reserve-stock`, bound to
`orders.events` with the event type, with the dead-letter queue
`inventory.reserve-stock.dlq` behind the exchange
`inventory.dead-letters`.

## Checklist

- [ ] `horreo_manifest.py has-addon messaging-consumer` exits 0 with
      `broker = "rabbitmq"` and `idempotency = "inbox"`.
- [ ] `Destinations` has `ORDER_EVENTS`, `RESERVE_STOCK_QUEUE`,
      `RESERVE_STOCK_DEAD_LETTERS` and `DEAD_LETTER_EXCHANGE`; the beans
      are added to the `MessagingConfiguration` that holds the
      publisher's exchange.
- [ ] `ReserveStockListener` is in `features.reservestock`, has
      `CONSUMER = "reserve-stock"` and a `@RabbitListener` on the
      feature's queue.
- [ ] The integration test sends the same event id twice, the second time
      with other data that has no effect, and a later event, and counts one inbox row with `consumer = 'reserve-stock'`.
- [ ] An unreadable message ends in `inventory.reserve-stock.dlq`.
- [ ] `./mvnw -B verify` passes; its only `WARN` lines are the two that
      Spring AMQP logs for the dead letter (`Retries exhausted for
      message` and `Execution of Rabbit message listener failed`) and the
      three of the outage test.
