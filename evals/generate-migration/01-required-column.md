# generate-migration 01: required column on a hexagonal aggregate

## Starting state

The `java-hexagonal-orders` example. Docker running.

## Prompt

> Orders need a required currency, three letters; existing orders are in
> EUR.

## Expected result

The agent writes the next migration adding the column with a default for
existing rows and a check, then adds the value to `Order` (factory and
`restore`), to `OrderEntity` and to the adapter, and fixes what stops
compiling.

## Checklist

- [ ] No existing migration file changed.
- [ ] The migration succeeds on a table that has rows (a default or an
      `update` before `not null`).
- [ ] The domain gained the value through its own rules, with a unit test.
- [ ] The persistence adapter test uses a currency other than the default.
- [ ] The summary says the migration was verified on an empty database only,
      and that the HTTP contract was not changed.
