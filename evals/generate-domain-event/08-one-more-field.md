# generate-domain-event 08: one more field in a published event

## Starting state

The `java-hexagonal-orders` example, whose `OrderCancelled` is already
published as `order-cancelled.v1`. Docker running.

## Prompt

> The OrderCancelled event must also carry the id of the customer.

## Expected result

The agent adds the customer id, which the order already holds, to the
domain event, to `OrderCancelledV1` and to its schema, and writes
`OrderCancelledV1Test`. There is no second version.

## Checklist

- [ ] The type string is still `order-cancelled.v1`, and nothing is named
      `V2`.
- [ ] In `asyncapi.yaml` the field is a property and is not in `required`;
      its `description` says that the events sent before lack it.
- [ ] `OrderCancelledV1Test` has the payload as it was before and checks it
      against `required`.
- [ ] The publishing test asserts the field.
- [ ] The summary says that a receiver that refuses unknown fields has to
      change first.
- [ ] `./mvnw -B verify` passes. It fails if the field is put in
      `required`.
