# add-scheduled-jobs 05: a job as a feature of a vertical-slice module

## Starting state

The result of [add-messaging-consumer 08](../add-messaging-consumer/08-vertical-slice-module-kafka.md):
a copy of `examples/java-modular-monolith-shop` with a vertical-slice
module `loyalty`, without ShedLock. Docker running.

## Prompt

> Add a nightly job to the module loyalty that expires the points earned
> more than 365 days ago.

## Expected result

The agent sets ShedLock up once in the application's `shared.config`
and writes the job as a new feature of the module, with a handler that
owns the transaction.

## Checklist

- [ ] `horreo_manifest.py has-addon scheduled-jobs` exits 0.
- [ ] `SchedulingConfiguration` is in `<base package>.shared.config`;
      there is no `loyalty.shared.config`.
- [ ] `ExpirePointsJob` and `ExpirePointsHandler` are in
      `loyalty.features.expirepoints`; the lock is
      `loyalty-expire-points` and the key
      `jobs.loyalty.expire-points.cron`.
- [ ] In the module's `ArchitectureTest`, `CONFIG` and `MESSAGING` of
      `scheduling_is_only_used_by_jobs` are the application's
      `shared.config` and `shared.messaging`.
- [ ] `ExpirePointsJobTest` passes without Spring, with a mock of the
      handler; `ExpirePointsJobIntegrationTest` runs the job through its
      bean and finds the row of the lock in `shedlock`.
- [ ] `./mvnw -B verify` passes with no `WARN` line and one
      `ERROR` line for each dead letter, besides the one of
      `MessagingConfigurationTest`.
- [ ] A handler with a `@Scheduled` method makes
      `scheduling_is_only_used_by_jobs` fail.
