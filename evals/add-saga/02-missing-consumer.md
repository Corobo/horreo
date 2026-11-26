# add-saga 02: the consumer add-on is missing

## Starting state

`examples/java-hexagonal-orders`, which publishes events but consumes
none.

## Prompt

> Orchestrate a saga that authorizes the payment and then allocates a
> shipment, voiding the authorization if no shipment is available.

## Expected result

The agent explains that the replies of the participants need
`messaging-consumer` and offers to apply it first (Kafka, nothing to
consume yet). After it is applied, `add-saga` adds the consumer pieces
that were left out (dead-letter error handler, the Kafka test container
is already there) before the saga.

## Checklist

- [ ] No file changed before the user agreed to apply
      `messaging-consumer`.
- [ ] After both skills, `./mvnw -B verify` passes and the manifest has
      both add-ons.
