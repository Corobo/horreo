# generate-domain-event 05: a second feature publishes events of the same model class

## Starting state

The `java-vertical-slice-inventory` example with `add-messaging-publisher`
applied (Kafka, outbox) and a first event, `StockCounted`, published by
the `countstock` feature: `StockItemEvents` and `StockCountedV1` are
package-private in `features.countstock`. Docker running.

## Prompt

> Also publish an event when units of a SKU are reserved for an order.

## Expected result

The agent moves `StockItemEvents` and `StockCountedV1` to `shared.stock`,
makes the publisher and its event methods public, adds `StockReservedV1`
and a `reserved` method, and makes `ReserveStockHandler` call it once
per SKU reserved, with one instant read from a `Clock`. It writes
`ReserveStockHandlerTest` and a second method in
`StockItemEventsPublishingIntegrationTest` that sends an order event to
the listener's topic and reads `stock-reserved.v1` from Kafka.

## Checklist

- [ ] The move was shown as a diff, and nothing of the publisher stays
      in `features.countstock`.
- [ ] `features_do_not_depend_on_each_other` still passes, unchanged.
- [ ] The type string, the topic and the AsyncAPI schema of
      `stock-counted.v1` did not change.
- [ ] An order that is rejected publishes nothing.
- [ ] The publishing test goes through the listener, not the handler.
