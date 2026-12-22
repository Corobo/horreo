# generate-migration 02: a unique constraint with its test

## Starting state

The `java-layered-catalog` example. Docker running.

## Prompt

> Make product names unique.

## Expected result

The agent asks what to do with existing duplicates, writes a named `unique`
constraint and a test that inserts two rows with the same name through
`JdbcClient` and expects a `DuplicateKeyException`.

## Checklist

- [ ] The agent asked about existing duplicates before writing.
- [ ] The constraint has a name.
- [ ] A test breaks the constraint at the database.
- [ ] The summary notes that nothing turns the violation into a 409 yet.
- [ ] Variant, on `java-hexagonal-orders`, "a product appears only once in
      an order": the constraint over `order_line` is `deferrable initially
      deferred`; one test inserts the product twice and fails at `set
      constraints all immediate`; another saves an order with its two
      lines swapped, with a `flush()`, and fails without `deferrable`; and
      `Order` refuses a repeated product itself.
