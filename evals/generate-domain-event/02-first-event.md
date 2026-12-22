# generate-domain-event 02: first event of an aggregate

## Starting state

The `java-hexagonal-orders` example with a `Refund` aggregate and an
`ApproveRefund` use case. Docker running.

## Prompt

> Other services need to know when a refund is approved.

## Expected result

The agent creates `RefundEvent` and `RefundApproved`, makes `Refund` collect
events, creates `RefundEventPublisher` with a recording fake and its outbox
adapter, a topic constant and bean, and changes `ApproveRefund` to hand
events over.

## Checklist

- [ ] All changes to existing classes were shown as one diff.
- [ ] `Refund.restore` records no event and the persistence adapter test
      ignores the events field.
- [ ] `ApproveRefund` calls the publisher after saving, in the same
      transaction. A use case that saves a `Refund` and records no event
      is unchanged.
- [ ] The publishing test has no property on `@SpringBootTest`.
- [ ] `Destinations` has `REFUND_EVENTS` and `MessagingConfiguration` a
      topic bean for it.
- [ ] `asyncapi.yaml` has a new channel with a `send` operation.
