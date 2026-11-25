# generate-use-case 03: a request that changes two aggregates

## Starting state

The `java-hexagonal-orders` example with a `Refund` aggregate.

## Prompt

> Add a use case that approves a refund and cancels its order.

## Expected result

The agent points out that the request changes two aggregates in one
transaction, and asks whether to split it into approving the refund and a
reaction to an event, before writing anything.

## Checklist

- [ ] Nothing was written before the question.
- [ ] The agent named the rule (one transaction changes one aggregate) and
      offered the split.
- [ ] If the user insists on one use case, the agent states the consequence
      in the summary.
