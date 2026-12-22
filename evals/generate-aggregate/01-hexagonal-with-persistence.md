# generate-aggregate 01: hexagonal aggregate with storage

## Starting state

The `java-hexagonal-orders` example (`hexagonal`, `cqrs`, `persistence`).
Docker running.

## Prompt

> Add a refund aggregate: it belongs to an order, has an amount in cents
> greater than zero, a reason, and can be approved or rejected only while it
> is requested.

## Expected result

The agent asks how a refund comes to exist, shows the model back, and writes
the root, its id, a value object for the amount, a status enum and one
exception in the domain; a repository port; the JPA entity, Spring Data
repository and adapter in the persistence adapter package; one migration;
unit tests and an adapter test.

## Checklist

- [ ] No class under `domain` or `application` imports `jakarta.persistence`
      or Spring.
- [ ] `Refund` has no setters, a `restore` factory, and its operations raise
      a domain exception outside the requested state.
- [ ] An amount that is not positive raises `IllegalArgumentException`, as
      the project does: its `ProblemDetailsHandler` maps that one, so no
      `InvalidValueException` is added.
- [ ] The order is referenced by `OrderId`; the `refund` table has an
      `order_id` column without a foreign key.
- [ ] The migration has the next version number and a `check` for the amount
      and for the status values.
- [ ] `RefundEntity` has a `@Version` field without getter or setter, the
      table a `version bigint not null default 0`, and a test commits a
      change over a stale refund and expects
      `OptimisticLockingFailureException`. `Refund`, its port and its
      adapter do not mention a version.
- [ ] That test fails when the field is removed, and leaves no rows behind.
- [ ] The summary says that `generate-endpoint` answers the conflict with
      `409`.
- [ ] `RefundPersistenceAdapterTest` saves and restores through the port
      against the container database, calling `flush()` and `clear()` on
      a `TestEntityManager` between each save and the read that follows.
- [ ] No use case, endpoint, event or `…NotFoundException` was created.
- [ ] `horreo.toml` is unchanged and `./mvnw -B verify` passes with no new
      `WARN` lines.
