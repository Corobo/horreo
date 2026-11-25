# generate-use-case 01: command in a hexagonal project with cqrs

## Starting state

The `java-hexagonal-orders` example with a `Refund` aggregate added by
`generate-aggregate`. Docker running.

## Prompt

> Add a use case to approve a refund.

## Expected result

The agent writes `ApproveRefundUseCase` and `ApproveRefundCommand` in the
command ports, `ApproveRefundService` in the command handlers,
`RefundNotFoundException` in the domain, an in-memory fake of
`RefundRepository`, a unit test, and a bean in `UseCaseConfiguration`
through `UseCaseTransactions.readWrite`.

## Checklist

- [ ] `ApproveRefundService` has no annotations and no rule of its own: it
      loads, calls `approve`, saves.
- [ ] `InMemoryRefundRepository` is public, in the `application` test
      package, and implements every method of the port.
- [ ] The test uses no Spring and no mocks, and covers the unknown refund.
- [ ] The agent showed the diff of `UseCaseConfiguration` before changing
      it.
- [ ] `ApplicationTests` and `ArchitectureTest` pass.
