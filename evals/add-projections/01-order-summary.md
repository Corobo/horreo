# add-projections 01: read model of another service's orders

## Starting state

`examples/java-hexagonal-shipping` with cqrs, persistence and
messaging-consumer, before projections. Docker running.

## Prompt

> Keep a summary of each order (customer, total, status) from the order
> events so we can query it here.

## Expected result

The agent agrees which fields are facts and which are state, adds
projection packages, a guarded upsert, a query port and dispatch in the
existing listener.

## Checklist

- [ ] A cancellation applied before the placement leaves the summary
      `CANCELLED` with customer and total filled in.
- [ ] Applying the placement twice changes nothing.
- [ ] The command side does not depend on the projection packages
      (`ArchitectureTest`).
- [ ] `./mvnw -B verify` passes.
