# generate-event-handler 01: a feature that reacts to an event

## Starting state

The `java-vertical-slice-inventory` example (Kafka, inbox) with a feature
whose handler releases reserved stock for an order. Docker running.

## Prompt

> When orders-service publishes order-cancelled.v1, release the stock of
> that order.

## Expected result

The agent asks for the publisher's contract or a sample message, writes
`<Feature>Listener` with its own consumer group and a payload record with
only the fields it reads, extends `asyncapi.yaml` and adds a consuming test
that sends the event twice.

## Checklist

- [ ] The type string was copied from the contract, not invented.
- [ ] The listener records the event in the inbox and calls the handler
      inside one transaction.
- [ ] The group id is `${spring.application.name}.<feature>`.
- [ ] The test proves a single effect after a duplicate by waiting for a
      third event.
- [ ] No second dead-letter topic or error handler was created.
