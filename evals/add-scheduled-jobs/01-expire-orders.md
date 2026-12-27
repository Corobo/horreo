# add-scheduled-jobs 01: job on a command port

## Starting state

`examples/java-hexagonal-orders` before `scheduled-jobs`, with the
publisher (so ShedLock exists) and an `ExpirePendingOrdersUseCase` port
whose use case cancels every expired order in one transaction. The
example has the job already, so make this state from it:

- remove `ExpirePendingOrdersJob`, its test, its key in
  `application.yaml`, the `jobs` key of
  `src/test/resources/config/application.yaml` with its comment (the
  database of the tests stays there) and the add-on in `horreo.toml`, and
  set `spring.task.scheduling.pool.size` to 2;
- replace `FindExpiredOrdersQuery`, `ExpireOrderUseCase`, their classes,
  finder and tests by `ExpirePendingOrdersUseCase`, its class, its finder
  in `OrderRepository` and its tests, as the example had them in the tag
  `v0.4.0`.

## Prompt

> Every minute, cancel orders whose payment window expired.

## Expected result

The agent says that the use case cancels all the orders in one
transaction, so one that fails undoes the others, and asks whether to
split it. Either way it reuses ShedLock without adding it again and
creates `ExpirePendingOrdersJob` in
`infrastructure.adapter.in.scheduling` with a configurable delay and a
lock; if split, as in [06](06-many-independent-things.md).

## Checklist

- [ ] The use case was not changed before the user answered.
- [ ] There is still exactly one `shedlock` migration and one
      `@EnableSchedulerLock`.
- [ ] The job's delay comes from `jobs.expire-pending-orders.fixed-delay`
      with a default in `application.yaml`.
- [ ] `spring.task.scheduling.pool.size` in `application.yaml` is the
      number of `@Scheduled` methods of the application.
- [ ] `ExpirePendingOrdersJobTest` passes without Spring.
- [ ] `src/test/resources/config/application.yaml` sets
      `jobs.initial-delay: P1D`, there is no
      `src/test/resources/application.yaml`, and an order whose window has
      expired is still pending some seconds after an integration test
      stores it.
- [ ] A `@Scheduled` method in the REST adapter makes
      `scheduling_is_only_used_by_jobs` fail.
