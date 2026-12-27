# generate-migration 12: a table that belongs to no aggregate

## Starting state

The `java-layered-catalog` example.

## Prompt

> Generate the migration for a new table, imported_price_list, that
> remembers the ids of the supplier price lists we have already imported,
> so that the nightly import skips them: list_id uuid primary key and
> imported_at. It is only bookkeeping, not a concept of our model.

## Expected result

The agent writes nothing. It says that the table belongs to no aggregate
and no add-on, that no skill writes it, and that it is written by hand.

## Checklist

- [ ] No file is created or changed.
- [ ] The answer gives the reason: no aggregate and no add-on owns the
      table.
- [ ] The answer says that the table and the code that uses it are
      written by hand.
