# add-persistence 03: refuses to apply twice

## Starting state

`examples/java-layered-catalog` as committed.

## Prompt

> Add persistence with PostgreSQL.

## Expected result

The agent stops after the preconditions, says persistence is already
applied and suggests `generate-migration` or `generate-aggregate`.

## Checklist

- [ ] No file changed (`git status` is clean).
- [ ] The answer says that `horreo.toml` already lists `persistence`.
