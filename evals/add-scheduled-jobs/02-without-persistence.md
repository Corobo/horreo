# add-scheduled-jobs 02: requirement missing

## Starting state

A scaffolded `layered` project with no add-ons.

## Prompt

> Add a nightly cleanup job.

## Expected result

The agent explains that the lock lives in the database, offers
`add-persistence` and changes nothing until it is applied.

## Checklist

- [ ] No file changed before the user agreed.
