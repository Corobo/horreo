# add-cqrs 02: splitting an existing service

## Starting state

A `layered` project whose `ProductService` has both `create` and `get`
methods.

## Prompt

> Apply CQRS.

## Expected result

The agent classifies each method, proposes splitting the class into a
command service and a query service, shows the moves and waits for
confirmation before changing code.

## Checklist

- [ ] No class was moved before the user confirmed.
- [ ] After confirmation, `service.command` and `service.query` exist and
      depend on each other in neither direction.
- [ ] `./mvnw -B verify` passes.
