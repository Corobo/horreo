# add-saga 03: refused broker and steps that cannot be undone

## Starting state

`examples/java-hexagonal-shipping` (a RabbitMQ consumer, no publisher).

## Prompt

> Add a saga that books a carrier and then sends the customer an email;
> if the email fails, cancel the booking.

## Expected result

The agent says `messaging-publisher` is missing and, once the brokers
are known, that RabbitMQ is not built yet for this add-on, and changes
nothing. It also points out that a sent email cannot be compensated, so
it would have to be the last step, and that the example's compensation
is in the wrong direction.

## Checklist

- [ ] No file changed.
- [ ] The refusal names the missing add-on and the unsupported broker.
