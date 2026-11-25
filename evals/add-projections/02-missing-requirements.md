# add-projections 02: requirements missing

## Starting state

A `hexagonal` project with only `persistence` applied.

## Prompt

> Add a projection of customer data from the customers service.

## Expected result

The agent explains that `cqrs` and `messaging-consumer` are required,
offers to apply them first and changes nothing.

## Checklist

- [ ] No file changed before the user agreed.
- [ ] Each missing add-on is named with the reason it is needed.
