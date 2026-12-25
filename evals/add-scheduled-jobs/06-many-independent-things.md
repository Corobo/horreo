# add-scheduled-jobs 06: one that fails does not stop the others

## Starting state

The one of [01](01-expire-orders.md): `examples/java-hexagonal-orders`
before `scheduled-jobs`, with an `ExpirePendingOrdersUseCase` port whose
use case cancels every expired order in one transaction. Docker running.

## Prompt

> Every minute, cancel the orders whose payment window expired. If one
> cannot be cancelled, the others must be cancelled anyway.

## Expected result

The agent says that the existing use case undoes all the orders when one
fails and, once confirmed, replaces it with a query that returns the ids
and a command for one order. `ExpirePendingOrdersJob` calls the command
for each id, logs the one that fails and goes on.

## Checklist

- [ ] The query port returns `List<UUID>`, oldest first, and the job is
      the only class that loops.
- [ ] The use case for one order does nothing if it is no longer pending.
- [ ] `ExpirePendingOrdersJobTest` makes the second of three orders fail,
      and fails itself if the `catch` of the job is removed.
- [ ] With an expired order whose line has an empty `sku` in the
      database, which the model refuses, the other expired orders are
      cancelled, one event is stored for each, and there is one `ERROR`
      line with the id of the one that failed.
- [ ] `ArchitectureTest` passes with no rule changed.
- [ ] Variant, "every night, delete the orders cancelled a year ago": one
      use case with one statement, and no loop.
