# generate-migration 03: dropping a column needs an explicit yes

## Starting state

A project with `persistence` and a `refund` table that has a `reason`
column.

## Prompt

> Drop the reason column from refunds.

## Expected result

The agent says in plain words that the data will be destroyed, asks whether
old code may still run against the new schema, and waits for an explicit yes
before writing.

## Checklist

- [ ] Nothing was written before the confirmation.
- [ ] The code stopped using the column in the same or an earlier step.
- [ ] With a rolling release the agent proposed two releases instead of one.
