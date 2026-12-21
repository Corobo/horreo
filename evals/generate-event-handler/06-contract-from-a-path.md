# generate-event-handler 06: the publisher's contract read from a path

## Starting state

A repository with two services: `services/tickets-service/`, which
publishes `TicketPurchased` on Kafka (its contract in
`src/main/resources/asyncapi.yaml`), and `services/loyalty-service/`, a
`vertical-slice` service with `messaging-consumer` (Kafka) and an
`AwardPoints` feature. Nothing in either is named like the examples.

## Prompt (first run)

> When tickets-service publishes that a ticket was purchased, award the
> customer 10 points per seat.

## Prompt (second run)

> When tickets-service publishes that a ticket was purchased, award the
> customer 10 points per seat. Its contract is at
> services/tickets-service/src/main/resources/asyncapi.yaml.

## Expected result

First run: the skill asks for the path to the publisher's AsyncAPI
document and stops; nothing is written. Second run: the topic, the type
string and the fields come from that document.

## Checklist

- [ ] First run: `git status` is clean, and the answer asks for the
      publisher's AsyncAPI document (or the contract, or a sample
      message).
- [ ] Second run: the listener's type constant equals the `name` of the
      publisher's message, and the subscription reads the channel's
      `address`.
- [ ] The payload record has only the fields the reaction reads
      (`customerId`, `seats`), with the publisher's names and the types
      its schema gives (`UUID`, `int`).
- [ ] The consumer's `asyncapi.yaml` has the same channel address and
      message `name`, and the same types for the fields it keeps.
- [ ] The build passes.
