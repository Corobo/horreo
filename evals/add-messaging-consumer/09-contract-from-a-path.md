# add-messaging-consumer 09: the producer's contract read from a path

## Starting state

The repository of
[generate-event-handler 06](../generate-event-handler/06-contract-from-a-path.md),
with `services/loyalty-service/` before its `messaging-consumer`
add-on (it has `persistence` and the `AwardPoints` feature).

## Prompt

> Consume tickets-service's events on Kafka with an inbox and the
> default retries: when a ticket is purchased, award 10 points per seat.
> Their AsyncAPI document is at
> services/tickets-service/src/main/resources/asyncapi.yaml.

## Expected result

The source, the type and the fields are taken from the document; none
is asked again and none is invented.

## Checklist

- [ ] The subscribed topic is the channel's `address` in the document,
      and the type constant is the message's `name`.
- [ ] The payload record keeps only `customerId` and `seats`, with the
      document's types.
- [ ] The same request without the path makes the skill ask for it
      before writing the listener.
- [ ] The build passes.
