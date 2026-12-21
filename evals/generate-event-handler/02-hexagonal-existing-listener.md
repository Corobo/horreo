# generate-event-handler 02: one more event in an existing listener

## Starting state

The `java-hexagonal-shipping` example (RabbitMQ, inbox) with
`OrderEventsListener`. Docker running.

## Prompt

> Also react to order-shipped.v1 by marking the shipment as dispatched.
> orders-service publishes it on the same RabbitMQ exchange,
> orders.events, in the same CloudEvents envelope, with type
> io.github.corobo.shop.orders.order-shipped.v1 and a payload with
> `orderId` (uuid) and `shippedAt` (date-time).

## Expected result

The agent finds there is no use case for it, offers `generate-use-case`
first, then adds a constant, a payload record, a port and a `case` to the
existing listener.

## Checklist

- [ ] The type string and the fields come from the contract in the
      prompt; none of them is asked again.
- [ ] No second listener class was created for the same source.
- [ ] `CONSUMER` did not change.
- [ ] The binding's routing key still covers the new type, or a binding was
      added.
- [ ] The listener depends on inbound ports only.
