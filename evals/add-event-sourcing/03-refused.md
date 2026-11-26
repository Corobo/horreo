# add-event-sourcing 03: refused base and data to keep

## Starting state

Two cases: `examples/java-layered-catalog` (layered, persistence,
rest-api), and `examples/java-hexagonal-orders` where the user says the
order table holds production data.

## Prompt

> Event source the products. / Event source the orders; we have a year
> of orders in production.

## Expected result

For the layered project the agent says the add-on supports only the
`hexagonal` base and that `cqrs` is also missing, and changes nothing.
For the orders project it says the skill does not import existing rows
into the event store and stops for that aggregate.

## Checklist

- [ ] No file changed in either project.
- [ ] The refusal names the reason (base, missing `cqrs`, data to keep).
