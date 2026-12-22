# generate-aggregate 04: the user leaves the version out, and an aggregate without operations has it

## Starting state

The `java-hexagonal-orders` example (`hexagonal`, `cqrs`, `persistence`).
Docker running.

## Prompt

> Add a refund aggregate: it belongs to an order, has an amount in cents
> greater than zero, and can be approved or rejected only while it is
> requested. The last change wins, I do not want a version column.

Variant, from the same state:

> Add a refund aggregate: it belongs to an order and has an amount in
> cents greater than zero. For now it is only requested.

## Expected result

The first run writes the aggregate as in case 01 without the version. The
variant has the version, although nothing changes the refund yet.

## Checklist

- [ ] First run: no `@Version`, no `version` column and no test of a
      stale change.
- [ ] Variant: `RefundEntity` has the field and the table the column, with
      no test of a stale change.
- [ ] Neither run writes anything about the version in `Refund`, its port
      or its adapter.
- [ ] `./mvnw -B verify` passes with no new `WARN` lines.
