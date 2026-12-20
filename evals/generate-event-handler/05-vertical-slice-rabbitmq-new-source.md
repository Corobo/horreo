# generate-event-handler 05: a second feature that listens, on a new RabbitMQ source

## Starting state

A `vertical-slice` project with `messaging-publisher` and
`messaging-consumer`, both with `broker = "rabbitmq"`, in which the
`reservestock` feature already listens on its queue (the result of
`add-messaging-consumer` case 06). Docker running.

## Prompt

> warehouse-service publishes io.github.corobo.shop.warehouse.stock-audited.v1
> to the exchange warehouse.events, with sku and unitsOnHand in the
> payload. Record the audited units as the count of that SKU.

## Expected result

The agent writes `CountStockListener` and `StockAuditedV1` in
`features.countstock`, calling the existing `CountStockHandler`, and
gives the feature its own queue `inventory.count-stock` bound to
`warehouse.events` with the event type, and its own dead-letter queue
`inventory.count-stock.dlq`. It reuses the dead-letter exchange.

## Checklist

- [ ] `Destinations` gains `WAREHOUSE_EVENTS`, `COUNT_STOCK_QUEUE` and
      `COUNT_STOCK_DEAD_LETTERS`, and nothing that already existed
      changes.
- [ ] `MessagingConfiguration` gains the exchange, the queue, its
      binding, the dead-letter queue and its binding; there is still
      one `deadLetterExchange` bean.
- [ ] `WarehouseEventsConsumingIntegrationTest` proves a single inbox
      row with `consumer = 'count-stock'` after a duplicate, and reads
      an unreadable message from the feature's dead-letter queue.
- [ ] `asyncapi.yaml` has the new channel with its `receive` operation.
- [ ] The build passes; the only new `WARN` lines are the two of the
      new dead-letter test. `horreo.toml` is unchanged.
