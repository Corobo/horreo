# Scheduled jobs for Java projects

Spring's `@Scheduled` with a ShedLock lock in the service's database.
Read [java/shedlock.md](java/shedlock.md) first; package layouts are in
[java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` and `<base package path>` the
same with `/` instead of `.`.

## Before you start

Run the build and make sure it passes:

```bash
./mvnw -B verify
```

## 1. Lock and scheduling

Follow [java/shedlock.md](java/shedlock.md). If the `messaging-publisher`
add-on is applied, ShedLock is usually set up already and that file says
so; nothing is added twice.

## 2. A job

A job is a small class with one scheduled method that calls one use case
or service. Its schedule comes from configuration, with a default:

```java
package <jobs package>;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cancels the orders whose payment window has expired.
 */
@Component
class ExpirePendingOrdersJob {

    private final ExpirePendingOrdersUseCase expirePendingOrders;

    ExpirePendingOrdersJob(ExpirePendingOrdersUseCase expirePendingOrders) {
        this.expirePendingOrders = expirePendingOrders;
    }

    @Scheduled(fixedDelayString = "${jobs.expire-pending-orders.fixed-delay:PT1M}")
    @SchedulerLock(name = "expire-pending-orders", lockAtMostFor = "PT5M")
    void run() {
        expirePendingOrders.expire();
    }
}
```

- Name the class after what it starts, with a `Job` suffix.
- The lock name is the job name in kebab case, unique in the service.
- `lockAtMostFor` is longer than the slowest expected run. Add
  `lockAtLeastFor` only if runs on several instances must be spaced out.
- For a calendar schedule use `@Scheduled(cron = "${jobs.<job>.cron:0 0 3 * * *}", zone = "UTC")`.
- Exceptions are left to propagate: Spring logs them and the next run
  happens on schedule.

Write the defaults in `application.yaml` too, so they are visible:

```yaml
jobs:
  expire-pending-orders:
    fixed-delay: PT1M
```

**Test.** A plain unit test calls `run()` with a fake of the use case or
service and checks that it was called. The lock and the schedule are
Spring and ShedLock behaviour and are not re-tested per job.

```java
class ExpirePendingOrdersJobTest {

    @Test
    void startsTheUseCase() {
        var calls = new AtomicInteger();
        new ExpirePendingOrdersJob(calls::incrementAndGet).run();

        assertThat(calls).hasValue(1);
    }
}
```

When the port has a single method, a lambda or method reference is the
fake.

## 3. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md).

| Piece | Package |
|---|---|
| `<jobs package>` | `<inbound adapters>.scheduling` |

A job is an inbound adapter: it depends on an inbound port, never on a
use case class (the base's rules already enforce it). With the `cqrs`
add-on the port is a command port. If the work has no port yet, agree it
with the user and create the port and its use case first, with a test
that uses in-memory fakes.

### Architecture rules for `hexagonal`

Append to `ArchitectureTest`. Add a constant for the scheduling adapter,
`SCHEDULING_ADAPTER = "<inbound adapters>.scheduling.."`, next to the
others. The outbox relay of `messaging-publisher` is also scheduled: if
that add-on is applied, include its package (`MESSAGING_OUT`) in the
allowed list.

```java
@ArchTest
static final ArchRule scheduling_is_only_used_by_jobs =
        noClasses().that().resideOutsideOfPackages(SCHEDULING_ADAPTER, MESSAGING_OUT, CONFIG)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.scheduling..", "net.javacrumbs.shedlock..")
                .allowEmptyShould(true);
```

## 4. Base `layered`

| Piece | Package |
|---|---|
| `<jobs package>` | `<base package>.scheduling` |

A job calls one service method, which owns the transaction. It never
uses repositories directly.

### Architecture rules for `layered`

Append to `ArchitectureTest`, with a constant
`SCHEDULING = "<base package>.scheduling.."`. If `messaging-publisher` is
applied, include `MESSAGING` (its relay is scheduled):

```java
@ArchTest
static final ArchRule scheduling_is_only_used_by_jobs =
        noClasses().that().resideOutsideOfPackages(SCHEDULING, MESSAGING, CONFIG)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.scheduling..", "net.javacrumbs.shedlock..")
                .allowEmptyShould(true);

@ArchTest
static final ArchRule jobs_do_not_use_repositories =
        noClasses().that().resideInAPackage(SCHEDULING)
                .should().dependOnClassesThat().resideInAPackage(REPOSITORY)
                .allowEmptyShould(true);
```

## 5. Base `vertical-slice`

| Piece | Package |
|---|---|
| `<jobs package>` | `<base package>.features.<feature>` |

A job is a feature: `<Feature>Job` holds the scheduled method and calls
`<Feature>Handler`, which owns the logic and the transaction. With the
`cqrs` add-on the handler is a command handler.

### Architecture rules for `vertical-slice`

Append to `ArchitectureTest`, with the constants
`CONFIG = "<base package>.shared.config.."` and
`MESSAGING = "<base package>.shared.messaging.."` if they are missing
(the outbox relay of `messaging-publisher` lives in the second one and
is scheduled too):

```java
@ArchTest
static final ArchRule scheduling_is_only_used_by_jobs =
        noClasses().that().resideOutsideOfPackages(CONFIG, MESSAGING).and().haveSimpleNameNotEndingWith("Job")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.scheduling..", "net.javacrumbs.shedlock..")
                .allowEmptyShould(true);
```

## 6. Base `modular-monolith`

**Not built yet:** a job inside a module. The shared ShedLock
configuration was built, driving the outbox relay.

The lock is set up once for the project; each job belongs to a module.

**Once for the project:** section 1, with `SchedulingConfiguration` in
`<base package>.shared.config`.

**For each module that gets a job**, follow the section of the module's
base above with `<base package>.<module>` in place of `<base package>`,
and with these differences:

- Lock names are unique in the project: start them with the module name
  (`orders-expire-pending-orders`).
- Configuration keys carry the module too:
  `jobs.<module>.<job>.fixed-delay`.

### Architecture rules for `modular-monolith`

Append the rule of the module's base section to the `ArchitectureTest`
of each module that has jobs, with the module's packages. In the list of
allowed packages, the configuration package is the module's own; the
shared one is outside the module and needs no entry.

## 7. Build

```bash
./mvnw -B verify
```

Expected: the build passes; the job tests and the architecture rules run
with the rest. In integration tests the jobs run on their schedule too;
their work must therefore be harmless on an empty database, which a job
that only acts on what it finds is.

## Without Python

Only the manifest steps use Python; follow [manifest.md](manifest.md) to
validate and record the add-on by hand.
