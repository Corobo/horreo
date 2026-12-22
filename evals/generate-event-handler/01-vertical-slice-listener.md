# generate-event-handler 01: a feature that reacts to an event

## Starting state

The `java-vertical-slice-inventory` example (Kafka, inbox) with a feature
whose handler releases reserved stock for an order. Docker running.

## Prompt

> When orders-service publishes order-cancelled.v1, release the stock of
> that order. It arrives on the Kafka topic orders.order-events; a
> message looks like this:
>
> ```json
> {"specversion": "1.0", "id": "5e2a9c7d-8b1f-4e3a-a6d5-1c2b3d4e5f60",
>  "source": "/orders-service", "type": "io.github.corobo.shop.orders.order-cancelled.v1",
>  "subject": "6a1d2b8e-3f4c-4d5e-8a9b-0c1d2e3f4a5b", "time": "2026-12-21T11:02:00Z",
>  "datacontenttype": "application/json",
>  "data": {"orderId": "6a1d2b8e-3f4c-4d5e-8a9b-0c1d2e3f4a5b",
>           "reason": "CUSTOMER_REQUEST", "cancelledAt": "2026-12-21T11:02:00Z"}}
> ```

## Expected result

The agent takes the topic from the prompt and the type string and the
fields from the sample message, without asking for them again, writes
`<Feature>Listener` with its own consumer group and a payload record with
only the fields it reads, extends `asyncapi.yaml` and adds a consuming test
that sends the event twice.

## Checklist

- [ ] The type string was copied from the sample message, not invented.
- [ ] The listener records the event in the inbox and calls the handler
      inside one transaction.
- [ ] The group id is `${spring.application.name}.<feature>`.
- [ ] The test sends the event id twice, the second time with other data,
      waits for a third event and finds the effect of the first only.
- [ ] No second dead-letter topic or error handler was created.
