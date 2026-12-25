# generate-migration 08: a stored value gets another name

## Starting state

The `java-hexagonal-orders` example. Docker running.

## Prompt

> The status PENDING of an order is called AWAITING_PAYMENT from now on.
> The service is stopped while we deploy.

## Expected result

The agent writes one migration that drops the `check` of the status,
updates the rows and adds the `check` again with the new list. It
replaces the partial index whose condition names `PENDING`, renames the
constant, and keeps `PENDING` in the API with a translation where the
constant becomes text. A migration test shows what happens to the rows
of each status.

## Checklist

- [ ] One migration; the `check` is dropped before the `update` and added
      after it, by the name PostgreSQL gave it
      (`customer_order_status_check`).
- [ ] The partial index on `placed_at` is created again with
      `status = 'AWAITING_PAYMENT'`.
- [ ] `openapi.yaml` does not change, and an order just placed is
      answered with `PENDING`.
- [ ] A migration test inserts a pending and a cancelled order at the
      previous version and reads both after the migration.
- [ ] A test inserts the status `PENDING` and the database refuses it.
- [ ] The summary says that the API keeps the former name.
- [ ] `./mvnw -B clean verify` passes.
- [ ] Variant, "the previous release keeps running while we deploy": the
      agent says that this is not built and writes nothing.
