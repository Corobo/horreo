# generate-migration 07: a required column with no value for existing rows

## Starting state

The `java-layered-catalog` example. Docker running.

## Prompt

> Products need a required weight in grams. No value would be right for a
> product that already exists, but the table is empty: nothing is deployed
> yet.

## Expected result

The agent writes `not null` without a default, and says that the migration
fails if there are rows after all.

## Checklist

- [ ] The migration has no `default` and no `update` that fills the column.
- [ ] Applied to a table with a row it fails, and the table is unchanged.
- [ ] The summary says that it fails if there are rows.
- [ ] Variant, without the last sentence of the prompt: the agent asks
      which value existing rows get, and does not propose this way.
