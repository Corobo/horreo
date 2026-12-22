# generate-aggregate 04: simultaneous changes are detected

## Starting state

The `java-hexagonal-orders` example (`hexagonal`, `cqrs`, `persistence`).
Docker running.

## Prompt

> Add a refund aggregate: it belongs to an order, has an amount in cents
> greater than zero, and can be approved or rejected only while it is
> requested. Two people may decide at the same time, and only one of the
> two decisions can count.

## Expected result

The agent writes the aggregate as in case 01, with a `@Version` field in
`RefundEntity`, a `version` column with a default in the migration, and a
test that commits a change while another transaction holds the same
refund.

## Checklist

- [ ] `RefundEntity` has the field, without getter or setter; `Refund`,
      its port and its adapter do not mention a version.
- [ ] The migration has `version bigint not null default 0`.
- [ ] The test expects `OptimisticLockingFailureException`, fails when the
      field is removed, and leaves no rows behind.
- [ ] The summary says that `generate-endpoint` answers the conflict with
      `409`.
- [ ] `./mvnw -B verify` passes with no new `WARN` lines.
