# generate-domain-event 07: several events in one request

## Starting state

The `java-hexagonal-orders` example with a use case that reviews an order
and approves or declines it, and another that reminds the customer of an
order. Docker running.

## Prompt

> Other services need to know when an order is approved, when it is
> declined and when its customer is reminded.

## Expected result

The agent lists the three, asks what it needs about all of them in one
round, and writes the approval and the refusal together, because they are
the two results of one operation, and then the reminder.

## Checklist

- [ ] There was one round of questions, and each event was confirmed.
- [ ] The tests of the first two and `ArchitectureTest` ran, and passed,
      before the third was started.
- [ ] A test of each result checks that the other event was not published.
- [ ] The full build ran after the last one, and not after each.
