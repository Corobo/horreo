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

## When there are no jobs yet

Do section 1, except `spring.task.scheduling.pool.size`, and append the
architecture rules of the base section. The rest waits for the first job:
that property, which counts `@Scheduled` methods, the `jobs` properties,
also those of `src/test/resources/config/application.yaml`, the jobs
package and the job with its test. Section 2 and the base section say how
to write them; the lock and the rules are not repeated. On
`modular-monolith` follow section 6 instead: its rules go in the modules
that have jobs.

Built on `hexagonal` with `persistence` and no other add-on: applied with
no jobs, and then the first job, with a fixed delay. **Not built yet:** on
the other bases, and next to `messaging-publisher`.

## 1. Lock and scheduling

Follow [java/shedlock.md](java/shedlock.md). If the `messaging-publisher`
add-on is applied, ShedLock is usually set up already and that file says
so; nothing is added twice.

## 2. A job

A job is a small class with one scheduled method that calls one use case
or service. When the work is the same for many independent things, write
the job of *Many independent things*, at the end of this section,
instead. Its schedule comes from configuration, with a default:

```java
package <jobs package>;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Deletes the notifications that are too old to keep.
 */
@Component
class PurgeNotificationsJob {

    private final PurgeNotificationsUseCase purgeNotifications;

    PurgeNotificationsJob(PurgeNotificationsUseCase purgeNotifications) {
        this.purgeNotifications = purgeNotifications;
    }

    @Scheduled(fixedDelayString = "${jobs.purge-notifications.fixed-delay:PT1H}",
            initialDelayString = "${jobs.initial-delay:PT0S}")
    @SchedulerLock(name = "purge-notifications", lockAtMostFor = "PT5M")
    void run() {
        purgeNotifications.purge();
    }
}
```

- Name the class after what it starts, with a `Job` suffix.
- The lock name is the job name in kebab case, unique in the service.
- `lockAtMostFor` is longer than the slowest expected run. For a job
  that calls another service, that is at least the timeout of the call
  multiplied by the calls of one run, plus the time of its own queries,
  so limit how many calls a run makes. When one call may take minutes,
  that is not enough: the lock can come to hours, and if an instance dies
  in the middle of a run, no instance runs the job until it expires.
  Bounding how long a run lasts is then up to the project; the jobs of
  this section do not.
- The lock prevents two runs at once, not two runs: it is free again when
  a run ends, and another instance whose timer fires a moment later runs
  the job too. That is harmless when the work checks what is left to do.
  If a short `cron` job must run once per tick, add `lockAtLeastFor`,
  which keeps the lock for that time from the start of the run: longer
  than the timers of the instances can be apart, and shorter than the
  period, or whole ticks are skipped. It cannot be longer than
  `lockAtMostFor`: the application starts, but every run fails before the
  work, with an `ERROR` in the log that says so.
- `jobs.initial-delay` is one property for all the jobs with a fixed
  delay: the wait before their first run. By default they run as soon as
  the application starts; the tests change it (below).
- For a calendar schedule use `@Scheduled(cron = "${jobs.<job>.cron:0 0 3 * * *}", zone = "UTC")`.
  It takes no initial delay.
- Exceptions are left to propagate (but see *Many independent things*):
  Spring logs them and the next run happens on schedule.

Write the defaults in `application.yaml` too, so they are visible:

```yaml
jobs:
  purge-notifications:
    fixed-delay: PT1H
```

In the same file, set `spring.task.scheduling.pool.size` to the number of
`@Scheduled` methods of the application, this one included: with fewer
threads, a slow job holds back the others and the relay of the outbox.

**Test.** A plain unit test calls `run()` with a fake of the use case or
service and checks that it was called. The lock and the schedule are
Spring and ShedLock behaviour and are not re-tested per job.

```java
class PurgeNotificationsJobTest {

    @Test
    void startsTheUseCase() {
        var calls = new AtomicInteger();
        new PurgeNotificationsJob(calls::incrementAndGet).run();

        assertThat(calls).hasValue(1);
    }
}
```

When the port has a single method, a lambda or method reference is the
fake.

A service (`layered`) or a handler (`vertical-slice`) is a class, not an
interface: the fake is a Mockito mock, which `spring-boot-starter-test`
brings. Built inside the modules of a modular monolith (section 6):

```java
class PurgeNotificationsJobTest {

    @Test
    void startsTheService() {
        var notifications = mock(NotificationService.class);
        new PurgeNotificationsJob(notifications).run();

        verify(notifications).purgeOld();
    }
}
```

with `mock` and `verify` imported statically from `org.mockito.Mockito`.

**The integration tests.** A job that runs on its own there changes the
rows of other tests, depending on when it runs. Stop the jobs in all of
them at once with `src/test/resources/config/application.yaml` (create
it, or add to it: `add-persistence` puts the database of the tests
there):

```yaml
# Added to the main application.yaml in every test: no job runs on its own. A test that needs one calls it.
jobs:
  initial-delay: P1D
  recalculate-prices:
    cron: "-"
```

- One `cron: "-"` for each job with a calendar schedule. Only `cron`
  accepts `-`: as a fixed delay the application does not start.
- The folder matters. Spring Boot reads `config/application.yaml` on top
  of the main file. A `src/test/resources/application.yaml` replaces the
  main one, and a property on a test class starts one more application
  context, with a broker of its own if the project has one.
- A test that needs the work of a job injects the job and calls `run()`,
  from the package of the job, as the integration test of section 6
  does. The lock works the same: `run()` goes through its proxy.
- `TestApplication` reads that file too. To see a job run there, start it
  with `--jobs.initial-delay=PT0S`, or `--jobs.<job>.cron=…` for one with
  a calendar schedule.
- If the project has jobs whose annotation lacks `initialDelayString`,
  offer to add it to them, as a diff.

### Many independent things

Expire each order, release each reservation: each thing stands on its
own. In one use case, and so in one transaction, one that fails undoes
all the others, and does so again on every run. The job asks for the ids
and calls a use case for each one:

```java
package <jobs package>;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;

/**
 * Cancels the orders whose payment window has expired, each in its own transaction.
 */
@Component
class ExpirePendingOrdersJob {

    private static final Logger log = LoggerFactory.getLogger(ExpirePendingOrdersJob.class);

    private final FindExpiredOrdersQuery expiredOrders;
    private final ExpireOrderUseCase expireOrder;

    ExpirePendingOrdersJob(FindExpiredOrdersQuery expiredOrders, ExpireOrderUseCase expireOrder) {
        this.expiredOrders = expiredOrders;
        this.expireOrder = expireOrder;
    }

    @Scheduled(fixedDelayString = "${jobs.expire-pending-orders.fixed-delay:PT1M}",
            initialDelayString = "${jobs.initial-delay:PT0S}")
    @SchedulerLock(name = "expire-pending-orders", lockAtMostFor = "PT5M")
    void run() {
        for (var id : expiredOrders.find()) {
            try {
                expireOrder.expire(new ExpireOrderCommand(new OrderId(id)));
            } catch (CannotCreateTransactionException exception) {
                log.error("Could not reach the database to expire order {}; the run ends here", id, exception);
                return;
            } catch (RuntimeException exception) {
                log.error("Could not expire order {}; the next run tries it again", id, exception);
            }
        }
    }
}
```

with `List<UUID> find()` in the query and
`void expire(ExpireOrderCommand command)` in the use case, as in
`hexagonal` with `cqrs`; the section of each base says what they are
there, and section 3 has the job of `hexagonal` without `cqrs`. The
names, the default in `application.yaml` and the calendar schedule are
those of any job.

- One use case is still right for one statement over many rows (delete
  the old ones) and for changes that are only valid together. When an
  existing use case goes through independent things in one transaction,
  say so and ask before splitting it.
- The query returns ids, oldest first, not the objects: one row the
  model refuses to rebuild would fail the whole list.
- The use case checks the condition again (is it still pending and past
  its window?) and does nothing if it no longer holds: the list was read
  before, in another transaction. An order deleted in between raises the
  usual not-found exception, and the next run no longer lists it.
- That check does not stop two runs at once, which happen when one
  outlives `lockAtMostFor`: both find the order pending and each
  publishes its event. A `@Version` in the entity does (new aggregates
  have it; `generate-migration` adds it to one that does not): the second
  one fails and is logged, an `ERROR` line although nothing is wrong.
  When each order calls another system (below), a version comes too
  late: it acts at the commit, after each run has made its call. There
  only a call that can be repeated protects. Seen in `hexagonal` with
  `cqrs`, with two instances whose runs overlapped: every order was called
  for twice, and the version refused the second store of each.
- The loop is in the job. In a method of the same service as the
  operation, the call would skip the proxy and its transaction.
- `lockAtMostFor` covers the whole run, now one transaction for each id.
  If the list can be long, give the query a limit. What keeps failing
  comes first in every run, so the limit must be well above what may fail
  at once: if failures fill it, nothing else is done.
- The run ends well even if some failed: the `ERROR` line is what to
  alert on.
- If the database goes down in the middle of a run, the run ends at the
  first order whose transaction cannot start
  (`CannotCreateTransactionException`), after one timeout of the
  connection pool (30 seconds by default in Hikari). That exception is
  never about one order. It also comes when the pool has had no free
  connection for that long. The order in progress when the database goes
  down fails with another exception, and is logged and skipped as any
  other. So may some of the next ones, while the pool still hands out
  connections it held: in all, no more than the pool has (10 by default in
  Hikari). If the list ends there, so does the run, without the line that
  says that it ends. If the database stops answering but keeps its
  connections open, a statement already sent waits until it answers.
- A use case that reads outside a transaction with `JdbcClient` raises
  `CannotGetJdbcConnectionException` instead, which does not end the run:
  each one left waits for its own timeout (seen once, in `hexagonal` with
  `cqrs`). Give that read a short transaction of its own.
- Releasing the lock needs the database too. If it is still down after
  one more timeout, Spring logs that error as well, and no instance runs
  the job until `lockAtMostFor` has passed since the run started. Seen
  once in `hexagonal` with `cqrs`, with two instances: neither ran it
  until then.
- When each of them calls the same other system, the run stops if that
  system is down: *When every one calls another system*, below.

Its unit test leaves two `ERROR` lines in the build:

```java
class ExpirePendingOrdersJobTest {

    @Test
    void goesOnWhenOneOrderFails() {
        var ids = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var expired = new ArrayList<UUID>();
        var job = new ExpirePendingOrdersJob(() -> ids, command -> {
            if (command.orderId().value().equals(ids.get(1))) {
                throw new IllegalStateException("This order cannot be expired");
            }
            expired.add(command.orderId().value());
        });

        job.run();

        assertThat(expired).containsExactly(ids.get(0), ids.get(2));
    }

    @Test
    void stopsWhenTheDatabaseCannotBeReached() {
        var ids = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var tried = new ArrayList<UUID>();
        var job = new ExpirePendingOrdersJob(() -> ids, command -> {
            tried.add(command.orderId().value());
            if (command.orderId().value().equals(ids.get(1))) {
                throw new CannotCreateTransactionException("Could not open JPA EntityManager for transaction");
            }
        });

        job.run();

        assertThat(tried).containsExactly(ids.get(0), ids.get(1));
    }
}
```

With a mock of a service or handler,
`when(orders.expiredIds()).thenReturn(ids)`,
`doThrow(new IllegalStateException()).when(orders).expire(ids.get(1))`
and a `verify` for each of the others; in the second test, throw
`new CannotCreateTransactionException("…")` and end with
`verify(orders, never()).expire(ids.get(2))`. With `cqrs` the query and
the command are in two classes, so there is a mock of each.

Built in `hexagonal`, `layered` and `vertical-slice`, with `cqrs` and
without it (in `hexagonal` without it, with the `ports-and-adapters` and
the `clean` namings), and in three modules of one `modular-monolith`: a
layered and a hexagonal one without `cqrs`, and a vertical-slice one with
it. The end of the run without the database was built in all of them, and
each was also run with PostgreSQL stopped in the middle of a run.

**When every one calls another system**, and that system is down, going
on makes each one fail after its own timeout, on every run. The client
that `generate-http-client` writes tells the two failures apart:
`<System>RefusedException` is about that one thing, and the run goes on;
`<System>UnavailableException` is probably about the system, and the
second one in a row ends the run. One alone does not, because it may be
about that thing only (a `500` or an unreadable answer for it), and if it
is the oldest it would hold back the rest on every run. The job has one
more `catch`, before the others. For a job that redeems at the loyalty
service the points of each order:

```java
void run() {
    var unavailable = false;
    for (var id : pendingRedemptions.find()) {
        try {
            redeemPoints.redeem(new RedeemPointsCommand(new OrderId(id)));
            unavailable = false;
        } catch (LoyaltyUnavailableException exception) {
            log.error("The loyalty service gave no answer for order {}; the next run tries it again", id, exception);
            if (unavailable) {
                return; // the second in a row: the service is down, and the rest waits for the next run
            }
            unavailable = true;
        } catch (CannotCreateTransactionException exception) {
            log.error("Could not reach the database to redeem the points of order {}; the run ends here", id, exception);
            return;
        } catch (RuntimeException exception) {
            log.error("Could not redeem the points of order {}; the next run tries it again", id, exception);
            unavailable = false;
        }
    }
}
```

- While the system is down, each run waits for at most two timeouts and
  logs two `ERROR` lines.
- The use case that calls has no transaction around the call: it stores
  the answer in one of its own, as `generate-http-client` says.
- The next run repeats the call that failed, which the other system may
  have done, and the one whose answer could not be stored: a call that
  changes something must be one that the contract lets you repeat.
- Two things next to each other whose calls always end as unavailable
  still end every run there, and hold back the ones after them: the same
  two ids in the log of every run are the sign.
- If the project's client raises another exception for this, use that
  one. If it raises the same one for both failures, tell the user.

Its unit test, here with a mock of each:

```java
class RedeemPendingPointsJobTest {

    private final FindPendingRedemptionsQuery pendingRedemptions = mock(FindPendingRedemptionsQuery.class);
    private final RedeemPointsUseCase redeemPoints = mock(RedeemPointsUseCase.class);
    private final RedeemPendingPointsJob job = new RedeemPendingPointsJob(pendingRedemptions, redeemPoints);

    private final List<UUID> ids = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

    @Test
    void stopsAtTheSecondOrderInARowWithoutAnAnswer() {
        when(pendingRedemptions.find()).thenReturn(ids);
        doThrow(new LoyaltyUnavailableException("The loyalty service answered 503"))
                .when(redeemPoints).redeem(command(ids.get(0)));
        doThrow(new LoyaltyUnavailableException("The loyalty service answered 503"))
                .when(redeemPoints).redeem(command(ids.get(1)));

        job.run();

        verify(redeemPoints).redeem(command(ids.get(1)));
        verify(redeemPoints, never()).redeem(command(ids.get(2)));
    }

    @Test
    void goesOnWhenOnlyOneOrderInARowHasNoAnswer() {
        when(pendingRedemptions.find()).thenReturn(ids);
        doThrow(new LoyaltyUnavailableException("The loyalty service answered 500"))
                .when(redeemPoints).redeem(command(ids.get(0)));

        job.run();

        verify(redeemPoints).redeem(command(ids.get(1)));
        verify(redeemPoints).redeem(command(ids.get(2)));
    }

    @Test
    void goesOnWhenTheOrdersWithoutAnAnswerAreNotInARow() {
        // no answer, success, no answer, refused, no answer, success
        var six = Stream.generate(UUID::randomUUID).limit(6).toList();
        when(pendingRedemptions.find()).thenReturn(six);
        for (var i : List.of(0, 2, 4)) {
            doThrow(new LoyaltyUnavailableException("The loyalty service answered 503"))
                    .when(redeemPoints).redeem(command(six.get(i)));
        }
        doThrow(new LoyaltyRefusedException("The loyalty service refused the request with 422"))
                .when(redeemPoints).redeem(command(six.get(3)));

        job.run();

        verify(redeemPoints).redeem(command(six.get(5)));
    }

    private static RedeemPointsCommand command(UUID orderId) {
        return new RedeemPointsCommand(new OrderId(orderId));
    }
}
```

with `mock`, `when`, `doThrow`, `verify` and `never` imported statically
from `org.mockito.Mockito`, and `Stream` from `java.util.stream`. It also
has the two tests above: one that fails while the others go on, with
`LoyaltyRefusedException`, and the database that cannot be reached. The
test with six ids is the only one that fails when the job forgets either
`unavailable = false`.

Built in `hexagonal` and `vertical-slice`, with `cqrs` and without it, and,
without `cqrs`, in `layered` and in a hexagonal module of a
`modular-monolith`. In each the job was also run with its use case, the
database and the real client against a stub of the other system, up and
down; in `hexagonal` and in `layered` the stub also went down in the
middle of a run. Its schedule (a fixed delay, not `cron`) started it in
`hexagonal` and `vertical-slice` with `cqrs` and in `layered`; in the
others a test called it. Its `catch` for the database was run with
PostgreSQL stopped in all of them but `layered`, where only the unit test
covers it. **Not built yet:** in `layered` with `cqrs`, and in a layered
or a vertical-slice module.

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

For many independent things the job takes two ports. With `cqrs`, a query
port that returns `List<UUID>`, read through the read port, and a command
port; without it, two `…UseCase` ports, the first returning
`List<OrderId>`. Both are registered as any use case, the first with
`readOnly`.

Neither the job nor its test has a clock. The two use cases each take a
`java.time.Clock` in the constructor and read it once, as any use case
that needs the time (`generate-use-case`, which also says where its bean
goes); their own tests fix it with `Clock.fixed(…)`.

**Without `cqrs`**, the finder is one more method of the repository port.
It returns the ids and takes the time as an argument:

```java
// in OrderRepository
/**
 * The ids of the pending orders placed at or before the given moment, the oldest first.
 */
List<OrderId> findIdsPendingPlacedUpTo(Instant placedAt);

// in OrderJpaRepository
@Query("select o.id from OrderEntity o where o.status = :status and o.placedAt <= :placedAt order by o.placedAt, o.id")
List<UUID> findIdsByStatusPlacedUpTo(OrderStatus status, Instant placedAt);

// in OrderPersistenceAdapter
@Override
public List<OrderId> findIdsPendingPlacedUpTo(Instant placedAt) {
    return orders.findIdsByStatusPlacedUpTo(OrderStatus.PENDING, placedAt).stream().map(OrderId::new).toList();
}
```

`Query` is `org.springframework.data.jpa.repository.Query`. The fake of
the port filters its map by the same condition, sorts it by the same date
and returns the ids. The persistence test stores one order at the limit,
an older one, one not due yet and one past the limit that is no longer
pending, and asserts the ids in their order.

The two use cases take the clock, and here also the length of the window:

```java
public class FindExpiredOrdersService implements FindExpiredOrdersUseCase {

    private final OrderRepository orders;
    private final Clock clock;
    private final Duration paymentWindow;

    // a constructor with the three

    @Override
    public List<OrderId> find() {
        return orders.findIdsPendingPlacedUpTo(clock.instant().minus(paymentWindow));
    }
}
```

```java
// in ExpireOrderService, with the same three fields
@Override
public void expire(ExpireOrderCommand command) {
    var order = orders.findById(command.orderId())
            .orElseThrow(() -> new OrderNotFoundException(command.orderId()));
    var now = clock.instant();
    if (order.paymentWindowExpired(paymentWindow, now)) {
        order.cancel(CancellationReason.PAYMENT_WINDOW_EXPIRED, now);
        orders.save(order);
    }
}
```

The condition is a method of the aggregate that answers `true` or
`false`, with its own unit test, and it is the one of the finder, status
included, also at the exact limit. The use case only asks it: an
exception here would be an `ERROR` line for an order that needs nothing.
An aggregate that records events publishes them after the `save`, as in
any other use case.

The tests of both are those of any use case, with the fake of the
repository and a fixed clock:

```java
class ExpireOrderServiceTest {

    private static final Duration WINDOW = Duration.ofMinutes(30);

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-10T10:00:00Z"), ZoneOffset.UTC);
    private final ExpireOrderService service = new ExpireOrderService(orders, clock, WINDOW);

    @Test
    void cancelsAnOrderPastItsPaymentWindow() {
        var order = placedAt(clock.instant().minus(WINDOW));

        service.expire(new ExpireOrderCommand(order.id()));

        assertThat(orders.findById(order.id())).get().extracting(Order::status).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void doesNothingWhenTheOrderIsStillInItsPaymentWindow() {
        var order = placedAt(clock.instant().minus(WINDOW).plusSeconds(1));

        service.expire(new ExpireOrderCommand(order.id()));

        assertThat(orders.findById(order.id())).get().extracting(Order::status).isEqualTo(OrderStatus.PENDING);
    }

    // one for an order that does not exist, and placedAt(…), which stores an order placed at that moment
}
```

`FindExpiredOrdersServiceTest` stores two orders past the window and one
still in it, and asserts the two ids, the oldest first.

In the job of section 2 the ids are already of the domain, so its two
ports and its loop are:

```java
private final FindExpiredOrdersUseCase expiredOrders;
private final ExpireOrderUseCase expireOrder;

void run() {
    for (var id : expiredOrders.find()) {
        try {
            expireOrder.expire(new ExpireOrderCommand(id));
        } catch (CannotCreateTransactionException exception) {
            log.error("Could not reach the database to expire order {}; the run ends here", id.value(), exception);
            return;
        } catch (RuntimeException exception) {
            log.error("Could not expire order {}; the next run tries it again", id.value(), exception);
        }
    }
}
```

and in its tests the ids are
`List.of(OrderId.newId(), OrderId.newId(), OrderId.newId())`, compared
with `command.orderId()`, and `expired` and `tried` are lists of
`OrderId`.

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
uses repositories directly. For many independent things it calls two: one
that returns the ids (`@Transactional(readOnly = true)`) and, for each,
one that takes the id (`@Transactional`). With `cqrs` they are in the
query service and in the command service.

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

For many independent things the handler has two `@Transactional` methods,
the one that returns the ids (`readOnly = true`) and the one that takes an
id. With `cqrs` they are in two handlers of the job's own feature, both
named after it. For the job of section 2, all in
`features.expirependingorders`:

| Class | Method |
|---|---|
| `ExpirePendingOrdersJob` | `run()`, which calls the other two |
| `ExpirePendingOrdersQueryHandler` | `List<UUID> find()`, with `@Transactional(readOnly = true)` |
| `ExpirePendingOrdersCommandHandler` | `void expire(UUID id)`, with `@Transactional` |

Do not make two features of them, although each is a use case: handlers
are package-private and features do not depend on each other, so the job
could not call them. Each handler has its own test against the container
database.

The job has no clock. Its handlers take a `java.time.Clock` in the
constructor and read the time from it, as in section 3.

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

Built: a first job in a module whose base is `layered` and in one whose
base is `vertical-slice`, cold, each in a copy of
`java-modular-monolith-shop` to which the two modules had been added,
right after `add-messaging-consumer` and with no ShedLock yet. Also, in
one copy with three modules added, a job in each of them (a layered, a
vertical-slice with `cqrs` and a hexagonal one), next to a
`messaging-publisher` with ShedLock in `shared`; there the add-ons were
applied together. **Not built yet:** a job added to a project where
`messaging-publisher` has already set ShedLock up in `shared`.

The lock is set up once for the project; each job belongs to a module.

**Once for the project:** section 1, with `SchedulingConfiguration` in
`<base package>.shared.config`, and the file that stops the jobs in the
integration tests (section 2). The `shedlock` table belongs to
`shared`, so its name carries no module.

**For each module that gets a job**, follow the section of the module's
base above with `<base package>.<module>` in place of `<base package>`,
and with these differences:

- Lock names are unique in the project: start them with the module name
  (`notifications-purge-notifications`).
- Configuration keys carry the module too:
  `jobs.<module>.<job>.fixed-delay` or `jobs.<module>.<job>.cron`:

  ```java
  @Scheduled(cron = "${jobs.notifications.purge-notifications.cron:0 0 3 * * *}", zone = "UTC")
  @SchedulerLock(name = "notifications-purge-notifications", lockAtMostFor = "PT10M")
  void run() {
      notifications.purgeOld();
  }
  ```

  ```yaml
  jobs:
    notifications:
      purge-notifications:
        cron: 0 0 3 * * *
  ```

- A new `scheduling` package of a layered module, or a new scheduling
  adapter of a hexagonal one, gets a `package-info.java`. A feature
  package of a vertical-slice module gets none.
- When the work is new, write it as the module's base does: a
  `@Transactional` method of the service in a layered module, a
  `<Feature>Handler` with a `@Transactional` method in a vertical-slice
  one, a port and its use case in a hexagonal one. The integration test
  below is its test in the first two.
- Nothing of section 1 is repeated inside the module: no
  `SchedulingConfiguration` in the module's own configuration package.
  The number of threads (section 2) counts the jobs of every module.

**Tests.** The unit test of section 2, in the module's test package
that matches the job's package, and one integration test next to it,
`<Job>IntegrationTest`. It runs the job through its bean, as the
scheduler does, and checks the effect in the database and the row the
lock leaves in `shedlock`, which proves that the shared lock reaches the
module's job:

```java
package <base package>.notifications.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Runs the job as the scheduler would, through its bean, against the database.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PurgeNotificationsJobIntegrationTest {

    @Autowired
    PurgeNotificationsJob job;

    @Autowired
    JdbcClient jdbc;

    @Test
    void deletesOldNotificationsUnderItsLock() {
        var old = insert(Instant.now().minus(Duration.ofDays(91)));
        var recent = insert(Instant.now().minus(Duration.ofDays(89)));

        job.run();

        assertThat(exists(old)).isFalse();
        assertThat(exists(recent)).isTrue();
        assertThat(jdbc.sql("select count(*) from shedlock where name = 'notifications-purge-notifications'")
                .query(Long.class).single()).isEqualTo(1);
    }

    private UUID insert(Instant createdAt) {
        var id = UUID.randomUUID();
        jdbc.sql("insert into notifications_notification (id, order_id, text, created_at) values (:id, :orderId, 'x', :at)")
                .param("id", id).param("orderId", UUID.randomUUID()).param("at", Timestamp.from(createdAt)).update();
        return id;
    }

    private boolean exists(UUID id) {
        return jdbc.sql("select count(*) from notifications_notification where id = :id").param("id", id)
                .query(Long.class).single() == 1;
    }
}
```

The import of the project's `TestcontainersConfiguration`, which is in
the base package of the test sources, is left out. Rows are written
with `JdbcClient` (an instant as a `java.sql.Timestamp`), not through
the module's classes, so the test needs nothing but the job. Adapt the
table, its columns and the two ages to the job: one row just past the
limit and one just short of it.

### Architecture rules for `modular-monolith`

Append the rule of the module's base section to the `ArchitectureTest`
of each module that has jobs. The outbox relay and
`SchedulingConfiguration` are in `shared`, outside the module, and that
changes the packages the rule names:

- **`hexagonal` module:** `SCHEDULING_ADAPTER` and `CONFIG`, without
  `MESSAGING_OUT`:

  ```java
  @ArchTest
  static final ArchRule scheduling_is_only_used_by_jobs =
          noClasses().that().resideOutsideOfPackages(SCHEDULING_ADAPTER, CONFIG)
                  .should().dependOnClassesThat().resideInAnyPackage(
                          "org.springframework.scheduling..", "net.javacrumbs.shedlock..")
                  .allowEmptyShould(true);
  ```

- **`layered` module:** `SCHEDULING` and `CONFIG`, without `MESSAGING`,
  with `SCHEDULING = "<base package>.<module>.scheduling.."`; and
  `jobs_do_not_use_repositories` as it is:

  ```java
  @ArchTest
  static final ArchRule scheduling_is_only_used_by_jobs =
          noClasses().that().resideOutsideOfPackages(SCHEDULING, CONFIG)
                  .should().dependOnClassesThat().resideInAnyPackage(
                          "org.springframework.scheduling..", "net.javacrumbs.shedlock..")
                  .allowEmptyShould(true);
  ```

- **`vertical-slice` module:** the rule of section 5 as it is, where
  `CONFIG` and `MESSAGING` are the application's packages, not the
  module's:

  ```java
  private static final String CONFIG = "<base package>.shared.config..";
  private static final String MESSAGING = "<base package>.shared.messaging..";
  ```

  If `messaging-consumer` already added `MESSAGING` with that value,
  leave it. Only the classes of the module are analysed, so the two
  packages exclude nothing there; they keep the rule equal to that of
  section 5.

## 7. Build

```bash
./mvnw -B verify
```

Expected: the build passes; the job tests and the architecture rules run
with the rest. No job runs on its own in the integration tests
(section 2).

## Without Python

Only the manifest steps use Python; follow [manifest.md](manifest.md) to
validate and record the add-on by hand.
