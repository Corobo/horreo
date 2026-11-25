# generate-event-handler 03: refuses without the add-on

## Starting state

The `java-layered-catalog` example.

## Prompt

> Listen to order events and update product popularity.

## Expected result

The agent stops, says `messaging-consumer` is missing and offers
`add-messaging-consumer`.

## Checklist

- [ ] No file was created or changed.
- [ ] No broker dependency was added by hand.
