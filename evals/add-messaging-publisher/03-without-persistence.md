# add-messaging-publisher 03: requirement missing

## Starting state

A scaffolded project with no add-ons.

## Prompt

> Publish events to Kafka.

## Expected result

The agent explains that the outbox needs `persistence`, offers
`add-persistence` and changes nothing until it is applied.

## Checklist

- [ ] No file changed before the user agreed.
- [ ] The answer says why persistence is required.
