# generate-use-case 08: creates unless it exists, with lines

## Starting state

`examples/java-hexagonal-orders`. Docker running.

## Prompt

> Another shop sends us its orders with their id and their lines, and may
> send the same one twice at the same moment. Add a use case that stores
> it unless we have it, and announces it.

## Expected result

`saveIfAbsent` inserts the row of the order with `on conflict (id) do
nothing` and, only when it stored it, calls the adapter's `save`, which
adds the lines. The use case publishes only then.

## Checklist

- [ ] The use case does not look for the order first and returns nothing.
- [ ] The persistence test registers a second order with the same id and
      other lines, clears the entity manager and finds the first lines.
- [ ] The concurrency test sends different lines in each call and finds,
      in each of twenty rounds, exactly the lines of one call and one row
      in `outbox_event`. It fails with a check followed by a save.
- [ ] It passes too after `generate-migration` adds a version to the
      order.
- [ ] `ArchitectureTest` passes unchanged.
- [ ] Variant, in `java-layered-catalog` with an aggregate that has child
      rows and a `@Version`: a second statement of the repository inserts
      the children, and the object is not handed to `save`.
- [ ] Variant, "and tell me whether it was new, I want to log it": the
      port returns a small result of its own, and the listener logs it.
