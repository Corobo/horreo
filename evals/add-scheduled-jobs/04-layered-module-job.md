# add-scheduled-jobs 04: a job in a layered module of a modular monolith

## Starting state

The result of [add-messaging-consumer 07](../add-messaging-consumer/07-layered-module-kafka.md):
a copy of `examples/java-modular-monolith-shop` with a layered module
`notifications`, without ShedLock. Docker running.

## Prompt

> Add a nightly job to the module notifications that deletes the
> notifications older than 90 days.

## Expected result

The agent sets ShedLock up once in the application's `shared.config`
and puts the job in the module, with the module's name in its lock and
in its configuration key.

## Checklist

- [ ] `horreo_manifest.py has-addon scheduled-jobs` exits 0.
- [ ] `SchedulingConfiguration` is in `<base package>.shared.config`,
      and there is none inside the module; one migration creates
      `shedlock`.
- [ ] `PurgeNotificationsJob` is in `notifications.scheduling`, calls a
      service method, and has the lock
      `notifications-purge-notifications` and the key
      `jobs.notifications.purge-notifications.cron`, with its default in
      `application.yaml`.
- [ ] `PurgeNotificationsJobTest` passes without Spring;
      `PurgeNotificationsJobIntegrationTest` runs the job through its
      bean, finds the old notification deleted and the recent one kept,
      and finds the row of the lock in `shedlock`.
- [ ] `./mvnw -B verify` passes with no `WARN` line and one
      `ERROR` line for each dead letter, besides the one of
      `MessagingConfigurationTest`;
      `ModularityTest` passes.
- [ ] `horreo_detect.py drift` reports no stray package for the module.
- [ ] A `@Scheduled` method in the module's service makes
      `scheduling_is_only_used_by_jobs` fail.
