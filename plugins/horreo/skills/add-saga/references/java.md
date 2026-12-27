# Sagas for Java projects

An orchestrated saga in a hexagonal service: a state machine in the
domain, use cases that apply each reply, commands sent through the
outbox and replies read through the inbox, and the saga's state in one
row with a version. The design is in horreo's ADR 0020. Package layouts
are in [java/layouts.md](java/layouts.md), messaging names and the
envelope in [java/messaging.md](java/messaging.md), the wiring of use
cases in [java/use-case-wiring.md](java/use-case-wiring.md) and
migration rules in [java/migrations.md](java/migrations.md).

`<base package>` is `project.base-package` from the manifest and
`<base package path>` the same with `/` instead of `.`. The listings
build an `OrderFulfilment` saga in an orders service:

| Step | Command (to) | Success reply | Failure reply | Deadline | Compensation |
|---|---|---|---|---|---|
| Reserve stock | `reserve-stock.v1` (inventory) | `stock-reserved.v1` | `stock-unavailable.v1` | 5 min | `release-stock.v1` |
| Charge payment | `charge-payment.v1` (payments) | `payment-charged.v1` | `payment-declined.v1` | 15 min | `refund-payment.v1` |

It starts when an order is placed (`order-placed.v1`, published by this
service). It ends `COMPLETED`, confirming the order, when the payment is
charged. It ends `CANCELLED`, with the order cancelled and the steps
done undone, when the stock is unavailable, the payment is declined, a
participant does not answer in time, or somebody else cancels the order
(`order-cancelled.v1`, also published by this service).

The last step has a compensation too: its success may arrive after the
order was cancelled or its deadline passed.

| Base | Broker | Supported |
|---|---|---|
| `hexagonal` | `kafka` | Yes: the sections below |
| `hexagonal` | `rabbitmq` | No: not built yet. Say so and stop |
| others | | No. The catalog refuses them |

Built: this saga, with everything below, on a copy of
`java-hexagonal-orders` (cqrs, persistence, rest-api, a Kafka publisher
with outbox, scheduled jobs) with the pieces of `messaging-consumer`
added for Kafka, once with a version in the order and once without, and
once with the deadlines left out as section 7 says. The files were
generated from these listings by a script and by hand, not by an agent.
Four races ran 20 rounds each, with both sides holding what they had
read before either wrote: a cancellation and the last reply, the event
of the cancellation and the last reply, a deadline and a reply, and two
instances of the job. The complete `asyncapi.yaml` was valid for
`@asyncapi/parser` 3.6.6. A second saga, the same one with other names
and participants, ran next to the first in one project.

An earlier version of this reference, without the success outcome, the
cancellation and the deadlines, was applied cold by agents to build two
other sagas; one of them is an example of the repository and CI builds
it. The review of this version built one more with it, cold (authorise
the payment, then book a pickup), before its last corrections.

The end of the job's run when the database cannot be reached (section 7)
came after those builds. With it, the code of sections 2 to 7 and the
tests that section 8 gives in full were built once more, on a copy of
`java-hexagonal-orders` moved to another domain, with Kafka, the
deadlines and no version in the aggregate. A script took the listed
files out of this reference, the rest was written by hand, and the
consumer pieces of section 1 were copied from an example of the
repository, without the test of a same-id redelivery. Of the use case
tests that section 8 only describes, that build had the one of
`GiveUpOnFulfilmentUseCase`.
Without the new `catch`, `stopsWhenTheDatabaseCannotBeReached` was the
only test of the project that failed.

The job was also run from the jar of that project, with 400 overdue
sagas and PostgreSQL stopped in the middle of a run, twice: the saga in
progress failed and was skipped, the next one ended the run after 30
seconds, and once PostgreSQL was back and the lock had expired the next
run gave up on the rest, each saga once. With PostgreSQL paused, and
with every connection of the pool taken, it did what section 7 says.

Then the whole of this version was built at once, on the same copy (with
`cqrs` and Kafka) but with a version in the aggregate: also the test of a
same-id redelivery, those of all the use cases that section 8 describes,
and the `asyncapi.yaml` of section 9, which tests compared with the
listener and with what the adapters send. A script wrote it from this
reference, not an agent, and the consumer pieces were copied from an
example again. With the answer of the inbox ignored, no `@Version` in the
entity and no new `catch` in the job, all in one build, only the three
tests of those rules failed.

That project was built twice more, whole: with the `clean` naming and
`cqrs`, its packages moved by a script, and with `ports-and-adapters`
without `cqrs`. The four races, the jar with PostgreSQL stopped and
`@asyncapi/parser` were not run with any of these three builds.

**Not built yet:** a last step that cannot be undone (section 3); adding
the cancellation and the deadlines to a saga generated before them,
which keeps working as it is; RabbitMQ; the `onion` naming; the `clean`
naming without `cqrs`; leaving out the deadlines with the `clean` naming
or without `cqrs`; a saga started by a command instead of an event.

**Limits to tell the user.** The saga does not wait for the answer to a
compensation: the participant must make it succeed. A cancelled saga
whose `unanswered` is not null never got its answer, so the participant
may still hold something. Look for those rows, and replay the dead
letters of the reply topics.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

**Listings.** They use the package names of `ports-and-adapters`, with
the `cqrs` sub-packages (`application.port.in.command`,
`application.usecase.command`); with another naming use the packages of
the same roles. Without `cqrs` (built with `ports-and-adapters`), the
inbound ports go in the inbound ports package itself and the use cases in
the use cases package; the query of section 7 is
`FindOverdueFulfilmentsUseCase`, returns `List<OrderId>`, which the job
passes on as it is, and reads `findOverdue`, one more method of
`OrderFulfilmentSagaRepository` instead of the port `OverdueFulfilments`.
The listings leave out the imports of the project's own classes
(`Order`, `OrderId`, `Outbox`, `EventEnvelope`, `Destinations` and so
on); add them. `DatabaseConfiguration`, which the `@DataJpaTest`
imports, is in the base package of the test sources; if the project does
not have it, the test imports `TestcontainersConfiguration`, from the
same package, like its other tests. Where the project already has code of
the same kind, its habits win over the listings in everything that is not
a rule of this reference.

**Names.** For a saga `<Name>` (`OrderFulfilment`): the state machine
is `<Name>Saga`, its steps `<short name>Step`, its commands a sealed
`<short name>Command` with one record per command, the table
`<name>_saga` in snake case, the listener `<Name>Listener` with the
consumer name `<name>` in kebab case. The short name drops the
aggregate (`Fulfilment`). A project may have several sagas, so ports,
beans, the job and its lock carry the short name too. What belongs to a
topic or to the aggregate is shared: a second saga reuses the constants
of `Destinations`, `OrderReferenceV1`, the dead-letter topic beans and
the operations and reasons of the aggregate that exist. If it asks the
same participant for the same thing, its commands, payloads and reply
port need names of their own (`HandleDeliveryStockReplyUseCase`). If two
sagas start from the same event, the start of each accepts the statuses
that the other one can leave, and only one of them changes the aggregate
on success.

**Contracts.** The type of the event that starts the saga is the one this
service already publishes: copy it from its adapter or `asyncapi.yaml`,
since the project may have a format of its own; the listings show the
default. Command types are `<receiver's base package>.<command>.v<major>`,
the command in kebab case and in the imperative (`reserve-stock`); the
receiver owns its command topic, `<receiver short name>.<aggregate>-commands`
(`inventory.stock-commands`). Replies are the participants' events,
named as in [java/messaging.md](java/messaging.md) and read from their
topics (`inventory.stock-events`). Use the names the user gave; propose
these when there are none, and say the participants must agree. So must
they on what the commands ask of them: the same command may arrive
twice, and a compensation may come long after their success and find
nothing left to undo.

**Correlation.** The subject of a reply is the participant's own
aggregate (a payment, a reservation), as
[java/messaging.md](java/messaging.md) says, so the saga finds itself
by the **saga's id in the payload** of every message it reads
(`orderId`), starting event included. Agree that field with the
participants. A reply whose id matches no saga changes nothing and leaves
only its row in the inbox, without a log line. The saga's own commands
have the saga's id as subject: they are about the order.

## 1. Consumer pieces that may be missing

The `messaging-consumer` add-on created the inbox table, `Inbox`,
`EventReader` and `InvalidEventException` in the inbound messaging
adapter. If it was applied with nothing to consume, the following may
still be missing; add each one that is not there. The error handler of
`MessagingConfiguration` (`kafkaErrorHandler`) is always written by that
add-on, and the saga counts on it: it retries what lost against another
change and sends the rest to `<topic>.<service short name>.dlt`. If the
project has none, stop and say that `add-messaging-consumer` describes it.

- `spring.kafka.consumer.auto-offset-reset: earliest` and
  `messaging.consumer.retries: 2` in `application.yaml`.
- `InvalidEventException` is public, for `MessagingConfiguration`. In a
  project where its constructor still takes a cause, pass `null`.
- In a project without a bean of the type `ProducerListener`, the bean
  `kafkaProducerListener` of `MessagingConfiguration` and its test, from
  *The contents of a message stay out of the log* in
  [java/messaging.md](java/messaging.md). The test leaves one `ERROR`
  line in the build.
- For the tests: `testcontainers-kafka` and `awaitility` (test scope)
  in `pom.xml`, and the Kafka container in `TestcontainersConfiguration`,
  as [java/messaging.md](java/messaging.md) shows.
- The consumer's tests that wait for the first listener: the test of
  `EventReader` (an unreadable body, `"data": null`, a payload of the
  wrong shape), a same-id redelivery handled once and, if the error
  handler names `CannotCreateTransactionException`, an event that
  outlasts a database that cannot be reached. The saga's listener is
  that first listener; write them as `add-messaging-consumer` describes.

## 2. The saga's table

A new migration, numbered as [java/migrations.md](java/migrations.md)
says, for example `V6__create_order_fulfilment_saga.sql`. One row per
saga instance, keyed by the saga's id; the columns are the data later
steps and compensations need, where the process stands and a version:

```sql
create table order_fulfilment_saga (
    order_id     uuid                     primary key,
    customer_id  uuid                     not null,
    amount_cents bigint                   not null check (amount_cents >= 0),
    step         varchar(32)              not null
        check (step in ('RESERVING_STOCK', 'CHARGING_PAYMENT', 'COMPLETED', 'CANCELLED')),
    unanswered   varchar(32)              check (unanswered in ('RESERVING_STOCK', 'CHARGING_PAYMENT')),
    deadline     timestamp with time zone,
    version      bigint                   not null,
    started_at   timestamp with time zone not null,
    updated_at   timestamp with time zone not null
);

create index order_fulfilment_saga_deadline_idx on order_fulfilment_saga (deadline) where deadline is not null;
```

The first `check` lists every step. `unanswered` is the step that was
waiting for its answer when the saga was cancelled, until that answer
arrives. `deadline` is null once the saga ends, so the index holds only
the sagas that wait. The table has no foreign key to the aggregate's
table: the saga refers to it by id only.

Keep in the saga what later steps and compensations need: here the
customer and the amount for the payment, copied from the order when the
saga starts. A list (the lines of the order, for a command sent after
the first reply) goes in a child table written with the saga's first
row; an agent following this skill cold did that, and it built green.
Passing the aggregate to the saga's method instead is **not built yet**.

## 3. The domain

All in the domain package.

**The steps**, final ones last, each with the time its participant has
to answer. It counts from the moment the command is stored, so an outage
of the broker or of this service, whose replies wait meanwhile, counts
too: make it longer than the ones you expect.

```java
package <base package>.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * Where the fulfilment of an order stands. {@code COMPLETED} and {@code CANCELLED} are final.
 */
public enum FulfilmentStep {
    RESERVING_STOCK(Duration.ofMinutes(5)),
    CHARGING_PAYMENT(Duration.ofMinutes(15)),
    COMPLETED(null),
    CANCELLED(null);

    private final Duration timeToAnswer;

    FulfilmentStep(Duration timeToAnswer) {
        this.timeToAnswer = timeToAnswer;
    }

    /**
     * Until when a step entered now waits for its answer, or null if it waits for none.
     */
    Instant deadline(Instant now) {
        return timeToAnswer == null ? null : now.plus(timeToAnswer);
    }
}
```

**The commands**: a sealed interface and one record per command,
including the compensations. They carry domain types and the saga's id:

```java
package <base package>.domain;

/**
 * A request the fulfilment of an order sends to another service.
 */
public sealed interface FulfilmentCommand permits ReserveStock, ChargePayment, ReleaseStock, RefundPayment {

    OrderId orderId();
}
```
```java
package <base package>.domain;

import java.util.List;

/**
 * Asks the inventory to hold the products of an order. The reservation is known by the order id.
 */
public record ReserveStock(OrderId orderId, List<OrderLine> lines) implements FulfilmentCommand {

    public ReserveStock {
        lines = List.copyOf(lines);
    }
}
```
```java
package <base package>.domain;

/**
 * Compensation of {@link ReserveStock}: asks the inventory to give back what it holds for an order.
 */
public record ReleaseStock(OrderId orderId) implements FulfilmentCommand {
}
```

`ChargePayment(OrderId orderId, CustomerId customerId, long
amountCents)` and its compensation `RefundPayment(OrderId orderId)` are
written the same way.

**The saga.** One method per reply, one for the cancellation of the
aggregate and one for a participant that does not answer. Each returns
`false`, changing nothing, when it does not fit where the saga stands:

| Step | Reserved | Unavailable | Charged | Declined | Order cancelled | No answer in time |
|---|---|---|---|---|---|---|
| `RESERVING_STOCK` | charge → `CHARGING_PAYMENT` | → `CANCELLED` | | | → `CANCELLED`, stock unanswered | the same |
| `CHARGING_PAYMENT` | | | → `COMPLETED` | release → `CANCELLED` | release → `CANCELLED`, payment unanswered | the same |
| `COMPLETED` | | | | | refund, release → `CANCELLED` | |
| `CANCELLED`, stock unanswered | release | nothing to undo | | | | |
| `CANCELLED`, payment unanswered | | | refund | nothing to undo | | |
| `CANCELLED` | | | | | | |

An empty cell changes nothing. A success that arrives after the saga
was cancelled is compensated, once: ignoring it would leave the stock
reserved, or the customer charged, for good. Show the user this table
with their steps before writing the class:

```java
package <base package>.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Saga that takes a placed order through the services that fulfil it: reserve the stock, then charge the payment.
 * If a step fails or gets no answer, or the order is cancelled meanwhile, the steps already done are compensated.
 *
 * <p>It decides what to ask next from each reply and records those requests as commands. Every method that changes it
 * returns whether it did: a reply that does not fit where the fulfilment stands (a duplicate, for example) changes
 * nothing.
 */
public final class OrderFulfilmentSaga {

    private final OrderId orderId;
    private final CustomerId customerId;
    private final long amountCents;
    private final Instant startedAt;
    private FulfilmentStep step;
    private FulfilmentStep unanswered;
    private Instant deadline;
    private Instant updatedAt;
    private final long version;
    private final List<FulfilmentCommand> commands = new ArrayList<>();

    private OrderFulfilmentSaga(OrderId orderId, CustomerId customerId, long amountCents, Instant startedAt,
            FulfilmentStep step, FulfilmentStep unanswered, Instant deadline, Instant updatedAt, long version) {
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.amountCents = amountCents;
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt");
        this.step = Objects.requireNonNull(step, "step");
        this.unanswered = unanswered;
        this.deadline = deadline;
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        this.version = version;
    }

    /**
     * Starts fulfilling a placed order: asks the inventory to reserve its lines.
     */
    public static OrderFulfilmentSaga start(Order order, Instant now) {
        var first = FulfilmentStep.RESERVING_STOCK;
        var fulfilment = new OrderFulfilmentSaga(order.id(), order.customerId(), order.totalCents(), now, first, null,
                first.deadline(now), now, 0);
        fulfilment.commands.add(new ReserveStock(order.id(), order.lines()));
        return fulfilment;
    }

    /**
     * Rebuilds a fulfilment from stored state. No rule is checked again and no command is recorded.
     */
    public static OrderFulfilmentSaga restore(OrderId orderId, CustomerId customerId, long amountCents, Instant startedAt,
            FulfilmentStep step, FulfilmentStep unanswered, Instant deadline, Instant updatedAt, long version) {
        return new OrderFulfilmentSaga(orderId, customerId, amountCents, startedAt, step, unanswered, deadline,
                updatedAt, version);
    }

    /**
     * The stock is held: charge the customer, or give it back if the fulfilment was cancelled meanwhile.
     */
    public boolean stockReserved(Instant now) {
        if (answeredLate(FulfilmentStep.RESERVING_STOCK, now)) {
            commands.add(new ReleaseStock(orderId));
            return true;
        }
        if (step != FulfilmentStep.RESERVING_STOCK) {
            return false;
        }
        moveTo(FulfilmentStep.CHARGING_PAYMENT, now);
        commands.add(new ChargePayment(orderId, customerId, amountCents));
        return true;
    }

    /**
     * The stock could not be held: the fulfilment is cancelled.
     */
    public boolean stockUnavailable(Instant now) {
        return refused(FulfilmentStep.RESERVING_STOCK, now);
    }

    /**
     * The customer was charged: the order is fulfilled, or the money goes back if the fulfilment was cancelled
     * meanwhile.
     */
    public boolean paymentCharged(Instant now) {
        if (answeredLate(FulfilmentStep.CHARGING_PAYMENT, now)) {
            commands.add(new RefundPayment(orderId));
            return true;
        }
        if (step != FulfilmentStep.CHARGING_PAYMENT) {
            return false;
        }
        moveTo(FulfilmentStep.COMPLETED, now);
        return true;
    }

    /**
     * The payment was declined: the fulfilment is cancelled.
     */
    public boolean paymentDeclined(Instant now) {
        return refused(FulfilmentStep.CHARGING_PAYMENT, now);
    }

    /**
     * The order was cancelled by somebody else: everything done for it is undone, also after the fulfilment completed.
     */
    public boolean orderCancelled(Instant now) {
        if (step == FulfilmentStep.CANCELLED) {
            return false;
        }
        abandon(now);
        return true;
    }

    /**
     * Gives up on a participant that did not answer before the deadline of the step.
     */
    public boolean noAnswer(Instant now) {
        if (deadline == null || now.isBefore(deadline)) {
            return false;
        }
        abandon(now);
        return true;
    }

    /**
     * Returns the commands recorded since the last call and forgets them.
     */
    public List<FulfilmentCommand> pullCommands() {
        var pulled = List.copyOf(commands);
        commands.clear();
        return pulled;
    }

    private boolean refused(FulfilmentStep asked, Instant now) {
        if (step != asked) {
            return answeredLate(asked, now);
        }
        undo(now);
        return true;
    }

    /** Cancels without the answer of the step in progress, which may still arrive. */
    private void abandon(Instant now) {
        unanswered = step == FulfilmentStep.COMPLETED ? null : step;
        undo(now);
    }

    /** Takes the answer that was missing when the fulfilment was cancelled, only once. */
    private boolean answeredLate(FulfilmentStep asked, Instant now) {
        if (unanswered != asked) {
            return false;
        }
        unanswered = null;
        updatedAt = now;
        return true;
    }

    /** Compensates the steps before the current one, the last one first, and cancels. */
    private void undo(Instant now) {
        if (step == FulfilmentStep.COMPLETED) {
            commands.add(new RefundPayment(orderId));
        }
        if (step == FulfilmentStep.COMPLETED || step == FulfilmentStep.CHARGING_PAYMENT) {
            commands.add(new ReleaseStock(orderId));
        }
        moveTo(FulfilmentStep.CANCELLED, now);
    }

    private void moveTo(FulfilmentStep next, Instant now) {
        step = next;
        deadline = next.deadline(now);
        updatedAt = now;
    }

    public OrderId orderId() {
        return orderId;
    }

    public CustomerId customerId() {
        return customerId;
    }

    public long amountCents() {
        return amountCents;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public FulfilmentStep step() {
        return step;
    }

    /**
     * The step whose answer was still missing when the fulfilment was cancelled, until it arrives.
     */
    public Optional<FulfilmentStep> unanswered() {
        return Optional.ofNullable(unanswered);
    }

    public Optional<Instant> deadline() {
        return Optional.ofNullable(deadline);
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    /**
     * Version of the stored state this fulfilment was loaded from, 0 if it is new. Saving fails if it changed.
     */
    public long version() {
        return version;
    }
}
```

**A step that cannot be undone** must be the last one and gets no
deadline (`null` in the enum, and it is never `unanswered`). While it
runs, a cancellation cannot stop it. Ask what should happen then; the
clean answer is that the aggregate refuses to be cancelled from the
moment that step is asked for, which needs a state of its own in the
aggregate. **Not built yet.**

**The aggregate.** The outcome on success changes it too: an order left
`PENDING` after a completed fulfilment would later be cancelled by the
job that expires unpaid orders. That job must also wait longer than all
the deadlines together, or it cancels orders whose saga is still in
time: agree the new value with the user. If the aggregate has no
operation for the success, add it,
with its event, as `generate-domain-event` does (show the diff): here
`CONFIRMED` in `OrderStatus`, `OrderConfirmed(OrderId orderId, Instant
occurredAt)` in the sealed `OrderEvent`, its payload `OrderConfirmedV1`
and its case in `OrderEventsOutboxAdapter`, and in `Order`:

```java
    /**
     * Confirms an order that was fulfilled. It records an {@link OrderConfirmed} event.
     */
    public void confirm(Instant now) {
        if (status != OrderStatus.PENDING) {
            throw new IllegalStateException("Order %s is %s and cannot be confirmed".formatted(id.value(), status));
        }
        status = OrderStatus.CONFIRMED;
        events.add(new OrderConfirmed(id, now));
    }
```

The outcome on failure needs a way to say why: here `STOCK_UNAVAILABLE`,
`PAYMENT_DECLINED` and `NO_ANSWER` in `CancellationReason`.

Look for everything that lists the values of those two enums: a `check`
of the database (a new migration replaces it), the `enum` of a field in
`openapi.yaml` and `asyncapi.yaml` (tell the user that callers and
consumers will see new values), a `switch`. Here the migration, for
example `V5__allow_confirmed_orders.sql`, is:

```sql
alter table customer_order drop constraint customer_order_status_check;
alter table customer_order add constraint customer_order_status_check
    check (status in ('PENDING', 'CONFIRMED', 'CANCELLED'));
```

**Cancelling after the success.** `Order.cancel` still accepts a
confirmed order, and the saga then undoes everything. If the user wants
a confirmed order to stay so, `cancel` must refuse it, which changes
what its callers get: agree it first.

**Two changes at the same moment.** A cancellation and the last reply
both change the order and only meet in its row. With a version there
(`@Version`; `generate-migration` adds it) the second one to commit
fails. If it is the reply, the listener tries it again, finds the order
cancelled and compensates; if it is the cancellation, its caller gets
the conflict, and `generate-endpoint` answers it with `409`.

Without a version both commit and one overwrites the other. The event of
the cancellation then undoes what was done, so the stock, the payment,
the saga and the order all end cancelled, but the events of the order do
not say so:

- If the reply was stored last, the order is `CONFIRMED` until that
  event arrives, and other services see `order-cancelled`,
  `order-confirmed` and `order-cancelled` again, this one with
  `CUSTOMER_REQUEST` whatever the first one said.
- If the cancellation was stored last, they see `order-cancelled` and
  `order-confirmed`, and nothing after: for them the cancelled order
  stays confirmed, for good.

If the entity has no version, tell the user this and recommend
`generate-migration` before the saga. An event-sourced aggregate needs
none: its store already refuses the second change.

## 4. The application

**Inbound ports**, in the command side of the inbound ports, each with
its command record: one to start the saga, one per participant's
replies, where a participant's answers become one record with the
outcome, and one for each other thing that moves it.

```java
package <base package>.application.port.in.command;

import java.util.Objects;

/**
 * The inventory's answer to a stock reservation: held or not.
 */
public record StockReplyCommand(OrderId orderId, boolean reserved) {

    public StockReplyCommand {
        Objects.requireNonNull(orderId, "orderId");
    }
}
```
```java
package <base package>.application.port.in.command;

/**
 * Moves the fulfilment of an order on after the inventory answered.
 */
public interface HandleStockReplyUseCase {

    void handle(StockReplyCommand command);
}
```

The others have the same shape, with `handle` as the method unless the
table says another. The last column is what their use case passes to
`FulfilmentProgress`, below:

| Port | Command | Change and reason |
|---|---|---|
| `StartOrderFulfilmentUseCase` | `StartOrderFulfilmentCommand(OrderId orderId)` | none, it is listed below; its method is `start` |
| `HandlePaymentReplyUseCase` | `PaymentReplyCommand(OrderId orderId, boolean charged)` | `paymentCharged` or `paymentDeclined`, `PAYMENT_DECLINED` |
| `UndoFulfilmentUseCase` | `UndoFulfilmentCommand(OrderId orderId)` | `OrderFulfilmentSaga::orderCancelled`, `CUSTOMER_REQUEST`; its method is `undo` |
| `GiveUpOnFulfilmentUseCase` | `GiveUpOnFulfilmentCommand(OrderId orderId)` | `OrderFulfilmentSaga::noAnswer`, `NO_ANSWER`; its method is `giveUp` |

The reason of `UndoFulfilmentUseCase` is used only when the order is
found not cancelled, which a version in the order makes impossible
(section 3). Do not take it from the event: undoing must not depend on a
reason this release may not know.

If nothing but the saga can cancel the aggregate, leave out
`UndoFulfilmentUseCase` and its case in the listener.

**Outbound ports**, in the outbound ports package: the saga's storage
and the sending of its commands:

```java
package <base package>.application.port.out;

import java.util.Optional;

/**
 * Stores the state of each order's fulfilment. Saving fails if the stored state changed since it was loaded.
 */
public interface OrderFulfilmentSagaRepository {

    void save(OrderFulfilmentSaga fulfilment);

    Optional<OrderFulfilmentSaga> findByOrderId(OrderId orderId);
}
```
```java
package <base package>.application.port.out;

import java.util.List;

/**
 * Hands the commands of a fulfilment over for sending to other services, in the same transaction as its new state.
 */
public interface FulfilmentCommandSender {

    void send(List<FulfilmentCommand> commands);
}
```

**Use cases**, in the command side of the use cases. Starting is
idempotent: a saga that exists is not started again, and an aggregate
that is no longer waiting for the process (here, an order that is no
longer pending) is skipped. On its first deployment the listener reads
the topic from the start, so every order still pending gets a saga. Tell
the user. **Known limit:** starting looks for the saga
and then saves it. The inbox keeps two deliveries of one message apart,
but two different messages that start the same saga at the same moment
would both find none, and the second would fail on the primary key and
be left to the listener's retry. That was not tried:

```java
package <base package>.application.usecase.command;

import java.time.Clock;

/**
 * Starts the fulfilment of a placed order, once. An order that is no longer pending is not fulfilled.
 */
public class StartOrderFulfilmentService implements StartOrderFulfilmentUseCase {

    private final OrderRepository orders;
    private final OrderFulfilmentSagaRepository fulfilments;
    private final FulfilmentCommandSender commands;
    private final Clock clock;

    public StartOrderFulfilmentService(OrderRepository orders, OrderFulfilmentSagaRepository fulfilments,
            FulfilmentCommandSender commands, Clock clock) {
        this.orders = orders;
        this.fulfilments = fulfilments;
        this.commands = commands;
        this.clock = clock;
    }

    @Override
    public void start(StartOrderFulfilmentCommand command) {
        if (fulfilments.findByOrderId(command.orderId()).isPresent()) {
            return;
        }
        var order = orders.findById(command.orderId())
                .orElseThrow(() -> new OrderNotFoundException(command.orderId()));
        if (order.status() != OrderStatus.PENDING) {
            return;
        }
        var fulfilment = OrderFulfilmentSaga.start(order, clock.instant());
        fulfilments.save(fulfilment);
        commands.send(fulfilment.pullCommands());
    }
}
```

Everything after the start goes through one class, so the outcome is
applied in one place. It looks at the aggregate before the change: when
the order is already cancelled, the event that says so may still be on
its way, and the saga learns it here, before the reply. That is what
settles the last reply that arrives just after a cancellation:

```java
package <base package>.application.usecase.command;

import java.time.Clock;
import java.time.Instant;
import java.util.function.BiPredicate;

/**
 * Moves the fulfilment of an order on, sends what it asks for next and, when it ends, confirms or cancels the order,
 * all in the caller's transaction. A change that does not fit where the fulfilment stands, or for an order this
 * service is not fulfilling, does nothing.
 */
public class FulfilmentProgress {

    private final OrderFulfilmentSagaRepository fulfilments;
    private final FulfilmentCommandSender commands;
    private final OrderRepository orders;
    private final OrderEventPublisher events;
    private final Clock clock;

    public FulfilmentProgress(OrderFulfilmentSagaRepository fulfilments, FulfilmentCommandSender commands,
            OrderRepository orders, OrderEventPublisher events, Clock clock) {
        this.fulfilments = fulfilments;
        this.commands = commands;
        this.orders = orders;
        this.events = events;
        this.clock = clock;
    }

    void advance(OrderId orderId, BiPredicate<OrderFulfilmentSaga, Instant> change, CancellationReason ifCancelled) {
        var found = fulfilments.findByOrderId(orderId);
        if (found.isEmpty()) {
            return;
        }
        var fulfilment = found.get();
        var order = orders.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        var now = clock.instant();
        // The event of a cancellation may still be on its way.
        var cancelled = order.status() == OrderStatus.CANCELLED && fulfilment.orderCancelled(now);
        var changed = change.test(fulfilment, now);
        if (!cancelled && !changed) {
            return;
        }
        fulfilments.save(fulfilment);
        commands.send(fulfilment.pullCommands());
        if (fulfilment.step() == FulfilmentStep.COMPLETED && order.status() == OrderStatus.PENDING) {
            order.confirm(now);
        } else if (fulfilment.step() == FulfilmentStep.CANCELLED && order.status() != OrderStatus.CANCELLED) {
            order.cancel(ifCancelled, now);
        } else {
            return;
        }
        orders.save(order);
        events.publish(order.pullEvents());
    }
}
```
```java
package <base package>.application.usecase.command;

/**
 * Applies the answer of the inventory to the fulfilment of an order.
 */
public class HandleStockReplyService implements HandleStockReplyUseCase {

    private final FulfilmentProgress progress;

    public HandleStockReplyService(FulfilmentProgress progress) {
        this.progress = progress;
    }

    @Override
    public void handle(StockReplyCommand command) {
        progress.advance(command.orderId(), (fulfilment, now) -> command.reserved()
                ? fulfilment.stockReserved(now) : fulfilment.stockUnavailable(now), CancellationReason.STOCK_UNAVAILABLE);
    }
}
```

Changing the aggregate is guarded by its status instead of letting its
exception roll back the reply: a failure there would leave the reply to
be retried and dead-lettered. If success changes nothing in the
aggregate, leave the branch of `confirm` out.

## 5. The adapters

**Destinations.** Add to `Destinations` the participants' topics this
service reads from and sends to (show the diff):

```java
    /** Kafka topic of stock events, owned by inventory-service: the replies to stock commands. */
    public static final String STOCK_EVENTS = "inventory.stock-events";

    /** Kafka topic of payment events, owned by payments-service: the replies to payment commands. */
    public static final String PAYMENT_EVENTS = "payments.payment-events";

    /** Kafka topic of stock commands, owned by inventory-service. */
    public static final String STOCK_COMMANDS = "inventory.stock-commands";

    /** Kafka topic of payment commands, owned by payments-service. */
    public static final String PAYMENT_COMMANDS = "payments.payment-commands";
```

**The listener**, in the inbound messaging adapter. One class for the
saga, with its own consumer group and inbox name, reading the topic of
this service's own events, for the start and for the cancellation of the
aggregate, and the topics of the replies. It reads only the saga's id
from each payload, with one record for all of them, and only for the
types the saga handles, so other events of the same topics are ignored
whatever their shape. The saga's own cancellations come back to it here and change
nothing, since it has already ended:

```java
package <base package>.infrastructure.adapter.in.messaging;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.UUID;

/**
 * The part of each event the fulfilment listener reads: the order it is about. The events of the order and every reply
 * of the inventory and payment services carry it as {@code orderId}; their other fields are ignored.
 */
record OrderReferenceV1(@JsonSetter(nulls = Nulls.FAIL) UUID orderId) {
}
```

`@JsonSetter` refuses an event or a reply without the id. The id has the
mark whatever the contracts say, because the saga cannot start or go on
without it; any other field follows *A field that the contract requires*
in [java/messaging.md](java/messaging.md), where the test of the record is
too.

```java
package <base package>.infrastructure.adapter.in.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Drives the fulfilment of orders: starts it when an order is placed, moves it on with each reply of the inventory and
 * payment services and undoes it when the order is cancelled, each message once. Every one of them carries the order
 * id in its payload.
 */
@Component
class OrderFulfilmentListener {

    static final String CONSUMER = "order-fulfilment";
    static final String ORDER_PLACED = "<base package>.order-placed.v1";
    static final String ORDER_CANCELLED = "<base package>.order-cancelled.v1";
    static final String STOCK_RESERVED = "io.github.corobo.shop.inventory.stock-reserved.v1";
    static final String STOCK_UNAVAILABLE = "io.github.corobo.shop.inventory.stock-unavailable.v1";
    static final String PAYMENT_CHARGED = "io.github.corobo.shop.payments.payment-charged.v1";
    static final String PAYMENT_DECLINED = "io.github.corobo.shop.payments.payment-declined.v1";

    private static final Logger log = LoggerFactory.getLogger(OrderFulfilmentListener.class);

    private final EventReader reader;
    private final Inbox inbox;
    private final TransactionTemplate transaction;
    private final StartOrderFulfilmentUseCase start;
    private final HandleStockReplyUseCase stockReply;
    private final HandlePaymentReplyUseCase paymentReply;
    private final UndoFulfilmentUseCase undo;

    OrderFulfilmentListener(EventReader reader, Inbox inbox, TransactionTemplate transaction,
            StartOrderFulfilmentUseCase start, HandleStockReplyUseCase stockReply,
            HandlePaymentReplyUseCase paymentReply, UndoFulfilmentUseCase undo) {
        this.reader = reader;
        this.inbox = inbox;
        this.transaction = transaction;
        this.start = start;
        this.stockReply = stockReply;
        this.paymentReply = paymentReply;
        this.undo = undo;
    }

    @KafkaListener(topics = {Destinations.ORDER_EVENTS, Destinations.STOCK_EVENTS, Destinations.PAYMENT_EVENTS},
            groupId = "${spring.application.name}.order-fulfilment")
    void on(String body) {
        handle(body);
    }

    void handle(String body) {
        var envelope = reader.envelope(body);
        transaction.executeWithoutResult(status -> {
            if (!inbox.firstDelivery(CONSUMER, envelope)) {
                log.debug("Skipping duplicate event {}", envelope.id());
                return;
            }
            switch (envelope.type()) {
                case ORDER_PLACED -> start.start(new StartOrderFulfilmentCommand(orderId(envelope)));
                case STOCK_RESERVED -> stockReply.handle(new StockReplyCommand(orderId(envelope), true));
                case STOCK_UNAVAILABLE -> stockReply.handle(new StockReplyCommand(orderId(envelope), false));
                case PAYMENT_CHARGED -> paymentReply.handle(new PaymentReplyCommand(orderId(envelope), true));
                case PAYMENT_DECLINED -> paymentReply.handle(new PaymentReplyCommand(orderId(envelope), false));
                case ORDER_CANCELLED -> undo.undo(new UndoFulfilmentCommand(orderId(envelope)));
                default -> log.debug("Ignoring event type {}", envelope.type());
            }
        });
    }

    private OrderId orderId(EventEnvelope envelope) {
        return new OrderId(reader.payload(envelope, OrderReferenceV1.class).orderId());
    }
}
```

**Sending the commands**, in the outbound messaging adapter: one
payload record per command, of JDK types, and the adapter of
`<short name>CommandSender`, which appends each command to the outbox
with its owner's type and topic:

```java
package <base package>.infrastructure.adapter.out.messaging;

import java.util.List;
import java.util.UUID;

/**
 * Payload of {@code io.github.corobo.shop.inventory.reserve-stock.v1}.
 */
record ReserveStockV1(UUID orderId, List<Line> lines) {

    record Line(String sku, int quantity) {
    }

    static ReserveStockV1 from(ReserveStock command) {
        return new ReserveStockV1(command.orderId().value(),
                command.lines().stream().map(line -> new Line(line.sku(), line.quantity())).toList());
    }
}
```

`ChargePaymentV1(UUID orderId, UUID customerId, long amountCents)`,
`ReleaseStockV1(UUID orderId)` and `RefundPaymentV1(UUID orderId)` are
written the same way.

```java
package <base package>.infrastructure.adapter.out.messaging;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sends the commands of a fulfilment to the services that own them, through the outbox in the caller's transaction.
 * The type of each command is named by its owner. Subject and payload carry the order id, which every reply carries
 * back in its payload.
 */
@Component
class FulfilmentCommandsOutboxAdapter implements FulfilmentCommandSender {

    private static final String SOURCE = "/orders-service";

    private final Outbox outbox;
    private final JsonMapper json;
    private final Clock clock;

    FulfilmentCommandsOutboxAdapter(Outbox outbox, JsonMapper json, Clock clock) {
        this.outbox = outbox;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public void send(List<FulfilmentCommand> commands) {
        for (var command : commands) {
            switch (command) {
                case ReserveStock reserve -> outbox.append(Destinations.STOCK_COMMANDS,
                        envelope("io.github.corobo.shop.inventory.reserve-stock.v1", command, ReserveStockV1.from(reserve)));
                case ChargePayment charge -> outbox.append(Destinations.PAYMENT_COMMANDS,
                        envelope("io.github.corobo.shop.payments.charge-payment.v1", command, ChargePaymentV1.from(charge)));
                case ReleaseStock release -> outbox.append(Destinations.STOCK_COMMANDS,
                        envelope("io.github.corobo.shop.inventory.release-stock.v1", command, ReleaseStockV1.from(release)));
                case RefundPayment refund -> outbox.append(Destinations.PAYMENT_COMMANDS,
                        envelope("io.github.corobo.shop.payments.refund-payment.v1", command, RefundPaymentV1.from(refund)));
            }
        }
    }

    private EventEnvelope envelope(String type, FulfilmentCommand command, Object payload) {
        return EventEnvelope.of(SOURCE, type, command.orderId().value().toString(), clock.instant(),
                json.valueToTree(payload));
    }
}
```

The adapter takes the `Clock` bean of the configuration package. If the
project has none, declare it there as
[java/use-case-wiring.md](java/use-case-wiring.md) says.

**The saga's state**, in the persistence adapter, with `JdbcClient`. A
new saga is inserted with version 1; an update must find the version it
was loaded with, or it fails. `OverdueFulfilments` is the read port of
section 7:

```java
package <base package>.infrastructure.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Stores the state of each fulfilment in one row, with a version: saving a fulfilment whose row changed since it was
 * loaded fails, so two changes made at the same time cannot both move it on.
 */
@Component
class OrderFulfilmentSagaJdbcAdapter implements OrderFulfilmentSagaRepository, OverdueFulfilments {

    private static final String INSERT = """
            insert into order_fulfilment_saga
                (order_id, customer_id, amount_cents, step, unanswered, deadline, version, started_at, updated_at)
            values (:orderId, :customerId, :amountCents, :step, :unanswered, :deadline, 1, :startedAt, :updatedAt)
            """;
    private static final String UPDATE = """
            update order_fulfilment_saga set step = :step, unanswered = :unanswered, deadline = :deadline,
                updated_at = :updatedAt, version = version + 1
            where order_id = :orderId and version = :version
            """;

    private final JdbcClient jdbc;

    OrderFulfilmentSagaJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(OrderFulfilmentSaga fulfilment) {
        var written = jdbc.sql(fulfilment.version() == 0 ? INSERT : UPDATE)
                .param("orderId", fulfilment.orderId().value())
                .param("customerId", fulfilment.customerId().value())
                .param("amountCents", fulfilment.amountCents())
                .param("step", fulfilment.step().name())
                .param("unanswered", fulfilment.unanswered().map(Enum::name).orElse(null))
                .param("deadline", fulfilment.deadline().map(Timestamp::from).orElse(null))
                .param("startedAt", Timestamp.from(fulfilment.startedAt()))
                .param("updatedAt", Timestamp.from(fulfilment.updatedAt()))
                .param("version", fulfilment.version())
                .update();
        if (written == 0) {
            throw new OptimisticLockingFailureException(
                    "Fulfilment of order %s changed after version %d".formatted(fulfilment.orderId().value(),
                            fulfilment.version()));
        }
    }

    @Override
    public Optional<OrderFulfilmentSaga> findByOrderId(OrderId orderId) {
        return jdbc.sql("""
                select order_id, customer_id, amount_cents, step, unanswered, deadline, version, started_at, updated_at
                from order_fulfilment_saga where order_id = :orderId
                """)
                .param("orderId", orderId.value())
                .query((row, number) -> toDomain(row))
                .optional();
    }

    @Override
    public List<UUID> findOverdue(Instant now) {
        return jdbc.sql("""
                select order_id from order_fulfilment_saga where deadline <= :now order by deadline limit 500
                """)
                .param("now", Timestamp.from(now))
                .query(UUID.class)
                .list();
    }

    private static OrderFulfilmentSaga toDomain(ResultSet row) throws SQLException {
        var unanswered = row.getString("unanswered");
        var deadline = row.getTimestamp("deadline");
        return OrderFulfilmentSaga.restore(new OrderId(row.getObject("order_id", UUID.class)),
                new CustomerId(row.getObject("customer_id", UUID.class)), row.getLong("amount_cents"),
                row.getTimestamp("started_at").toInstant(), FulfilmentStep.valueOf(row.getString("step")),
                unanswered == null ? null : FulfilmentStep.valueOf(unanswered),
                deadline == null ? null : deadline.toInstant(),
                row.getTimestamp("updated_at").toInstant(), row.getLong("version"));
    }
}
```

An `OptimisticLockingFailureException`, of the saga's row or of the
aggregate's, rolls back the whole message; the listener's error handler
retries it, both are loaded again, and a reply that no longer fits is
ignored or compensated.

## 6. Wiring

Register the use cases in `UseCaseConfiguration`, as
[java/use-case-wiring.md](java/use-case-wiring.md) says, all with
`readWrite` (show the diff). `FulfilmentProgress` is not a port: it runs
inside the transaction of the use case that calls it.

```java
    @Bean
    FulfilmentProgress fulfilmentProgress(OrderFulfilmentSagaRepository fulfilments, FulfilmentCommandSender commands,
            OrderRepository orders, OrderEventPublisher events, Clock clock) {
        return new FulfilmentProgress(fulfilments, commands, orders, events, clock);
    }

    @Bean
    StartOrderFulfilmentUseCase startOrderFulfilmentUseCase(OrderRepository orders,
            OrderFulfilmentSagaRepository fulfilments, FulfilmentCommandSender commands, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(StartOrderFulfilmentUseCase.class,
                new StartOrderFulfilmentService(orders, fulfilments, commands, clock), transactions);
    }

    @Bean
    HandleStockReplyUseCase handleStockReplyUseCase(FulfilmentProgress progress,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(HandleStockReplyUseCase.class, new HandleStockReplyService(progress),
                transactions);
    }
```

The other use cases that take `FulfilmentProgress` are registered like
the last one.

Add a dead-letter topic for each topic the listener reads
(`ORDER_EVENTS`, `STOCK_EVENTS`, `PAYMENT_EVENTS`) that has none yet, in
`MessagingConfiguration`:

```java
    @Bean
    NewTopic orderEventsDeadLetters() {
        return TopicBuilder.name(Destinations.ORDER_EVENTS + ".orders.dlt").partitions(1).build();
    }
```

## 7. Deadlines

They need the `scheduled-jobs` add-on
(`horreo_manifest.py has-addon scheduled-jobs`). Without it, tell the
user that a participant that never answers leaves the saga waiting and
that `add-scheduled-jobs` provides what is missing. If they do not want
it now, leave out this section, `noAnswer`, the `deadline` of the saga,
its table and its adapter, the times of the enum, `NO_ANSWER` and
`GiveUpOnFulfilmentUseCase`; keep `unanswered`, which cancellations need.

A job finds the sagas past their deadline and gives up on each in a
transaction of its own, so that one that fails does not stop the rest.
The query port and its read port, in the query side of each:

```java
package <base package>.application.port.in.query;

import java.util.List;
import java.util.UUID;

/**
 * Finds the orders whose fulfilment waits for an answer that should have arrived already.
 */
public interface FindOverdueFulfilmentsQuery {

    List<UUID> find();
}
```
```java
package <base package>.application.port.out.query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Reads which fulfilments are past the deadline of their step, the oldest deadline first.
 */
public interface OverdueFulfilments {

    List<UUID> findOverdue(Instant now);
}
```

Its use case, `FindOverdueFulfilmentsService` in the query side, returns
`overdue.findOverdue(clock.instant())`. Register it with
`readOnly`. The job goes in the scheduling adapter:

```java
package <base package>.infrastructure.adapter.in.scheduling;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;

/**
 * Gives up on the fulfilments whose current step got no answer in time, each in its own transaction.
 */
@Component
class OverdueFulfilmentsJob {

    private static final Logger log = LoggerFactory.getLogger(OverdueFulfilmentsJob.class);

    private final FindOverdueFulfilmentsQuery overdueFulfilments;
    private final GiveUpOnFulfilmentUseCase giveUpOnFulfilment;

    OverdueFulfilmentsJob(FindOverdueFulfilmentsQuery overdueFulfilments,
            GiveUpOnFulfilmentUseCase giveUpOnFulfilment) {
        this.overdueFulfilments = overdueFulfilments;
        this.giveUpOnFulfilment = giveUpOnFulfilment;
    }

    @Scheduled(fixedDelayString = "${jobs.overdue-fulfilments.fixed-delay:PT1M}",
            initialDelayString = "${jobs.initial-delay:PT0S}")
    @SchedulerLock(name = "overdue-fulfilments", lockAtMostFor = "PT5M")
    void run() {
        for (var id : overdueFulfilments.find()) {
            try {
                giveUpOnFulfilment.giveUp(new GiveUpOnFulfilmentCommand(new OrderId(id)));
            } catch (OptimisticLockingFailureException exception) {
                log.info("The fulfilment of order {} changed meanwhile; the next run looks at it again", id);
            } catch (CannotCreateTransactionException exception) {
                log.error("Could not reach the database to give up on the fulfilment of order {}; the run ends here", id,
                        exception);
                return;
            } catch (RuntimeException exception) {
                log.error("Could not give up on the fulfilment of order {}; the next run tries it again", id, exception);
            }
        }
    }
}
```

Write its default in `application.yaml` and set the scheduler's threads
to the number of `@Scheduled` methods of the application, this one
included:

```yaml
spring:
  task:
    scheduling:
      pool:
        size: 4

jobs:
  overdue-fulfilments:
    fixed-delay: PT1M
```

- `jobs.initial-delay` keeps the job from running on its own in the
  integration tests, where it would give up on any saga past its
  deadline, also one that another test left. `add-scheduled-jobs` sets it
  in `src/test/resources/config/application.yaml`; if it is not there,
  add it:

  ```yaml
  jobs:
    initial-delay: P1D
  ```

- A deadline is noticed up to one run of the job later. A reply that
  arrives in between is still in time.
- `noAnswer` checks the deadline again, since the list was read before,
  in another transaction. When a reply, or the job of another instance,
  changes the saga at the same moment, the version lets one through.
  If the reply loses, its retry compensates it; if the job loses, it
  says so at `INFO`, and its next run no longer finds the saga.
- The limit of the query must stay well above the sagas that can fail
  at once: they come first in every run.
- If the database goes down in the middle of a run, the run ends at the
  first saga whose transaction cannot start
  (`CannotCreateTransactionException`), after one timeout of the
  connection pool (30 seconds by default in Hikari). That exception is
  never about one saga. It also comes when the pool has had no free
  connection for that long. The saga in progress when the database goes
  down fails with another exception, and is logged and skipped as any
  other. It was the only one in the two runs of this job; in the jobs of
  `add-scheduled-jobs`, whose run ends the same way, some of the next
  ones failed so too: in all, no more than the pool has (10 by default in
  Hikari). If the database stops answering but keeps its connections
  open, a statement already sent waits until it answers.
- Releasing the lock needs the database too. If it is still down after
  one more timeout, Spring logs that error as well, and no instance runs
  the job until `lockAtMostFor` has passed since the run started.

## 8. Tests

**The state machine**, a unit test next to the saga in the test
sources. Every cell of the table of section 3, the empty ones included:

```java
package <base package>.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderFulfilmentSagaTest {

    private static final Instant NOW = Instant.parse("2026-11-26T10:00:00Z");
    private static final List<OrderLine> LINES = List.of(new OrderLine("MUG-1", 2, 1200));

    private final Order order = Order.place(OrderId.newId(), new CustomerId(UUID.randomUUID()), LINES, NOW);
    private final ReleaseStock releaseStock = new ReleaseStock(order.id());
    private final RefundPayment refundPayment = new RefundPayment(order.id());

    @Test
    void startingAsksTheInventoryToReserveTheLines() {
        var fulfilment = OrderFulfilmentSaga.start(order, NOW);

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.RESERVING_STOCK);
        assertThat(fulfilment.pullCommands()).containsExactly(new ReserveStock(order.id(), LINES));
    }

    @Test
    void reservedStockIsFollowedByChargingTheTotal() {
        var fulfilment = reserving();

        assertThat(fulfilment.stockReserved(NOW)).isTrue();

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.CHARGING_PAYMENT);
        assertThat(fulfilment.pullCommands())
                .containsExactly(new ChargePayment(order.id(), order.customerId(), 2400));
    }

    @Test
    void aChargedPaymentCompletesTheFulfilment() {
        var fulfilment = charging();

        assertThat(fulfilment.paymentCharged(NOW)).isTrue();

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.COMPLETED);
        assertThat(fulfilment.deadline()).isEmpty();
        assertThat(fulfilment.pullCommands()).isEmpty();
    }

    @Test
    void unavailableStockCancelsWithNothingToCompensate() {
        var fulfilment = reserving();

        assertThat(fulfilment.stockUnavailable(NOW)).isTrue();

        assertCancelled(fulfilment);
        assertNothingElseFits(fulfilment);
    }

    @Test
    void aDeclinedPaymentReleasesTheStockAndCancels() {
        var fulfilment = charging();

        assertThat(fulfilment.paymentDeclined(NOW)).isTrue();

        assertCancelled(fulfilment, releaseStock);
        assertNothingElseFits(fulfilment);
    }

    @Test
    void aReplyOfAnotherStepChangesNothing() {
        var reserving = reserving();
        assertThat(reserving.paymentCharged(NOW)).isFalse();
        assertThat(reserving.paymentDeclined(NOW)).isFalse();
        assertThat(reserving.step()).isEqualTo(FulfilmentStep.RESERVING_STOCK);

        var charging = charging();
        assertThat(charging.stockReserved(NOW)).isFalse();
        assertThat(charging.stockUnavailable(NOW)).isFalse();
        assertThat(charging.step()).isEqualTo(FulfilmentStep.CHARGING_PAYMENT);
        assertThat(charging.pullCommands()).isEmpty();
    }

    @Test
    void stockReservedAfterTheOrderWasCancelledIsReleasedOnce() {
        var fulfilment = reserving();
        assertThat(fulfilment.orderCancelled(NOW)).isTrue();
        assertCancelled(fulfilment);
        assertThat(fulfilment.paymentCharged(NOW)).isFalse();

        assertThat(fulfilment.stockReserved(NOW)).isTrue();

        assertCancelled(fulfilment, releaseStock);
        assertNothingElseFits(fulfilment);
    }

    @Test
    void aPaymentChargedAfterTheOrderWasCancelledIsRefundedOnce() {
        var fulfilment = charging();
        assertThat(fulfilment.orderCancelled(NOW)).isTrue();
        assertCancelled(fulfilment, releaseStock);
        assertThat(fulfilment.stockReserved(NOW)).isFalse();

        assertThat(fulfilment.paymentCharged(NOW)).isTrue();

        assertCancelled(fulfilment, refundPayment);
        assertNothingElseFits(fulfilment);
    }

    @Test
    void aRefusalAfterTheOrderWasCancelledLeavesNothingToUndo() {
        var reserving = reserving();
        reserving.orderCancelled(NOW);
        assertThat(reserving.stockUnavailable(NOW)).isTrue();
        assertCancelled(reserving);
        assertNothingElseFits(reserving);

        var charging = charging();
        charging.orderCancelled(NOW);
        charging.pullCommands();
        assertThat(charging.paymentDeclined(NOW)).isTrue();
        assertCancelled(charging);
        assertNothingElseFits(charging);
    }

    @Test
    void cancellingAFulfilledOrderUndoesEveryStepTheLastOneFirst() {
        var fulfilment = charging();
        fulfilment.paymentCharged(NOW);

        assertThat(fulfilment.orderCancelled(NOW)).isTrue();

        assertCancelled(fulfilment, refundPayment, releaseStock);
        assertNothingElseFits(fulfilment);
    }

    @Test
    void aStepIsGivenUpOnlyAfterItsDeadline() {
        var fulfilment = reserving();

        assertThat(fulfilment.noAnswer(NOW.plus(Duration.ofMinutes(5)).minusNanos(1))).isFalse();
        assertThat(fulfilment.noAnswer(NOW.plus(Duration.ofMinutes(5)))).isTrue();

        assertCancelled(fulfilment);
        assertThat(fulfilment.stockReserved(NOW)).isTrue();
        assertCancelled(fulfilment, releaseStock);
        assertNothingElseFits(fulfilment);
    }

    @Test
    void theLastStepIsGivenUpAfterItsOwnDeadline() {
        var fulfilment = charging();

        assertThat(fulfilment.noAnswer(NOW.plus(Duration.ofMinutes(5)))).isFalse();
        assertThat(fulfilment.noAnswer(NOW.plus(Duration.ofMinutes(15)))).isTrue();

        assertCancelled(fulfilment, releaseStock);
        assertThat(fulfilment.paymentCharged(NOW)).isTrue();
        assertCancelled(fulfilment, refundPayment);
        assertNothingElseFits(fulfilment);
    }

    private void assertCancelled(OrderFulfilmentSaga fulfilment, FulfilmentCommand... sent) {
        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.CANCELLED);
        assertThat(fulfilment.deadline()).isEmpty();
        assertThat(fulfilment.pullCommands()).containsExactly(sent);
    }

    private void assertNothingElseFits(OrderFulfilmentSaga fulfilment) {
        assertThat(fulfilment.stockReserved(NOW)).isFalse();
        assertThat(fulfilment.stockUnavailable(NOW)).isFalse();
        assertThat(fulfilment.paymentCharged(NOW)).isFalse();
        assertThat(fulfilment.paymentDeclined(NOW)).isFalse();
        assertThat(fulfilment.orderCancelled(NOW)).isFalse();
        assertThat(fulfilment.noAnswer(NOW.plus(Duration.ofDays(1)))).isFalse();
        assertThat(fulfilment.unanswered()).isEmpty();
        assertThat(fulfilment.pullCommands()).isEmpty();
    }

    private OrderFulfilmentSaga reserving() {
        var fulfilment = OrderFulfilmentSaga.start(order, NOW);
        fulfilment.pullCommands();
        return fulfilment;
    }

    private OrderFulfilmentSaga charging() {
        var fulfilment = reserving();
        fulfilment.stockReserved(NOW);
        fulfilment.pullCommands();
        return fulfilment;
    }
}
```

**Fakes** of the two outbound ports, next to the existing fakes of the
use case tests: `InMemoryOrderFulfilmentSagaRepository`, a map by order
id, and `RecordingFulfilmentCommandSender`, whose `sent()` returns every
command it was given.

**Use cases**, with the fakes. At least: starting twice sends one
command, an order that is cancelled and one that is confirmed get no
saga, each outcome of each participant, a second reply that changes
nothing, and a success that finds the aggregate cancelled. The test of
the last participant:

```java
package <base package>.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HandlePaymentReplyServiceTest {

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    private final InMemoryOrderFulfilmentSagaRepository fulfilments = new InMemoryOrderFulfilmentSagaRepository();
    private final RecordingFulfilmentCommandSender commands = new RecordingFulfilmentCommandSender();
    private final RecordingOrderEventPublisher events = new RecordingOrderEventPublisher();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);
    private final HandlePaymentReplyService service = new HandlePaymentReplyService(
            new FulfilmentProgress(fulfilments, commands, orders, events, clock));

    @Test
    void aDeclinedPaymentReleasesTheStockAndCancelsTheOrder() {
        var order = chargingPayment();

        service.handle(new PaymentReplyCommand(order.id(), false));

        assertThat(commands.sent()).containsExactly(new ReleaseStock(order.id()));
        assertThat(orders.findById(order.id())).get().extracting(Order::status).isEqualTo(OrderStatus.CANCELLED);
        assertThat(events.published()).singleElement().isInstanceOf(OrderCancelled.class);
    }

    @Test
    void aSecondDeclineChangesNothing() {
        var order = chargingPayment();
        service.handle(new PaymentReplyCommand(order.id(), false));

        service.handle(new PaymentReplyCommand(order.id(), false));

        assertThat(commands.sent()).hasSize(1);
        assertThat(events.published()).hasSize(1);
    }

    @Test
    void aChargedPaymentConfirmsTheOrder() {
        var order = chargingPayment();

        service.handle(new PaymentReplyCommand(order.id(), true));

        assertThat(step(order)).isEqualTo(FulfilmentStep.COMPLETED);
        assertThat(commands.sent()).isEmpty();
        assertThat(orders.findById(order.id())).get().extracting(Order::status).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(events.published()).singleElement().isInstanceOf(OrderConfirmed.class);
    }

    @Test
    void aPaymentChargedForACancelledOrderIsUndoneBeforeTheEventOfTheCancellationArrives() {
        var order = chargingPayment();
        order.cancel(CancellationReason.CUSTOMER_REQUEST, clock.instant());
        order.pullEvents();
        orders.save(order);

        service.handle(new PaymentReplyCommand(order.id(), true));

        assertThat(step(order)).isEqualTo(FulfilmentStep.CANCELLED);
        assertThat(commands.sent()).containsExactly(new ReleaseStock(order.id()), new RefundPayment(order.id()));
        assertThat(orders.findById(order.id())).get().extracting(Order::status).isEqualTo(OrderStatus.CANCELLED);
        assertThat(events.published()).isEmpty();
    }

    @Test
    void aReplyForAnOrderThisServiceIsNotFulfillingIsIgnored() {
        service.handle(new PaymentReplyCommand(OrderId.newId(), true));

        assertThat(commands.sent()).isEmpty();
    }

    private FulfilmentStep step(Order order) {
        return fulfilments.findByOrderId(order.id()).orElseThrow().step();
    }

    private Order chargingPayment() {
        var order = Order.place(OrderId.newId(), new CustomerId(UUID.randomUUID()),
                List.of(new OrderLine("MUG-1", 1, 1200)), clock.instant());
        orders.save(order);
        order.pullEvents();
        var fulfilment = OrderFulfilmentSaga.start(order, clock.instant());
        fulfilment.stockReserved(clock.instant());
        fulfilment.pullCommands();
        fulfilments.save(fulfilment);
        return order;
    }
}
```

Write the tests of the other use cases the same way. That of
`UndoFulfilmentUseCase` includes an order that is `CONFIRMED` (everything
is undone and it ends cancelled), and that of `GiveUpOnFulfilmentUseCase`
a deadline that has not passed.

**The job**, with a query that returns three ids and a use case that
throws for the second one: the other two are given up, unless the
database cannot be reached, which ends the run there:

```java
package <base package>.infrastructure.adapter.in.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.CannotCreateTransactionException;

class OverdueFulfilmentsJobTest {

    @Test
    void goesOnWhenOneFulfilmentFails() {
        var ids = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var givenUp = new ArrayList<UUID>();
        var job = new OverdueFulfilmentsJob(() -> ids, command -> {
            if (command.orderId().value().equals(ids.get(1))) {
                throw new IllegalStateException("This fulfilment cannot be given up");
            }
            givenUp.add(command.orderId().value());
        });

        job.run();

        assertThat(givenUp).containsExactly(ids.get(0), ids.get(2));
    }

    @Test
    void stopsWhenTheDatabaseCannotBeReached() {
        var ids = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var tried = new ArrayList<UUID>();
        var job = new OverdueFulfilmentsJob(() -> ids, command -> {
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

**The saga's state**, against PostgreSQL:

```java
package <base package>.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;

@DataJpaTest
@Import({DatabaseConfiguration.class, OrderFulfilmentSagaJdbcAdapter.class})
class OrderFulfilmentSagaJdbcAdapterTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    OrderFulfilmentSagaRepository fulfilments;

    @Autowired
    OverdueFulfilments overdue;

    @Test
    void storesAndRestoresAFulfilment() {
        var fulfilment = OrderFulfilmentSaga.start(newOrder(), NOW);

        fulfilments.save(fulfilment);

        assertThat(fulfilments.findByOrderId(fulfilment.orderId())).get().usingRecursiveComparison()
                .ignoringFields("commands", "version").isEqualTo(fulfilment);
    }

    @Test
    void savingAMovedFulfilmentStoresItsStep() {
        var fulfilment = OrderFulfilmentSaga.start(newOrder(), NOW);
        fulfilments.save(fulfilment);
        var loaded = fulfilments.findByOrderId(fulfilment.orderId()).orElseThrow();

        loaded.stockReserved(NOW);
        fulfilments.save(loaded);

        assertThat(fulfilments.findByOrderId(fulfilment.orderId())).get().satisfies(stored -> {
            assertThat(stored.step()).isEqualTo(FulfilmentStep.CHARGING_PAYMENT);
            assertThat(stored.version()).isEqualTo(2);
        });
    }

    @Test
    void storesTheStepACancelledFulfilmentStillWaitsFor() {
        var fulfilment = OrderFulfilmentSaga.start(newOrder(), NOW);
        fulfilments.save(fulfilment);
        var loaded = fulfilments.findByOrderId(fulfilment.orderId()).orElseThrow();

        loaded.orderCancelled(NOW);
        fulfilments.save(loaded);

        assertThat(fulfilments.findByOrderId(fulfilment.orderId())).get().satisfies(stored -> {
            assertThat(stored.unanswered()).contains(FulfilmentStep.RESERVING_STOCK);
            assertThat(stored.deadline()).isEmpty();
        });
    }

    @Test
    void findsOnlyTheFulfilmentsPastTheirDeadlineTheOldestFirst() {
        var late = startedAt(NOW.minus(Duration.ofHours(1)));
        var later = startedAt(NOW.minus(Duration.ofHours(2)));
        var recent = startedAt(NOW);
        var ended = startedAt(NOW.minus(Duration.ofHours(3)));
        var loaded = fulfilments.findByOrderId(ended).orElseThrow();
        loaded.stockUnavailable(NOW);
        fulfilments.save(loaded);

        assertThat(overdue.findOverdue(NOW)).containsSubsequence(later.value(), late.value())
                .doesNotContain(recent.value(), ended.value());
    }

    @Test
    void refusesToSaveAFulfilmentThatChangedSinceItWasLoaded() {
        var fulfilment = OrderFulfilmentSaga.start(newOrder(), NOW);
        fulfilments.save(fulfilment);
        var first = fulfilments.findByOrderId(fulfilment.orderId()).orElseThrow();
        var second = fulfilments.findByOrderId(fulfilment.orderId()).orElseThrow();
        first.stockReserved(NOW);
        fulfilments.save(first);

        second.stockUnavailable(NOW);

        assertThatThrownBy(() -> fulfilments.save(second)).isInstanceOf(OptimisticLockingFailureException.class);
    }

    private OrderId startedAt(Instant instant) {
        var fulfilment = OrderFulfilmentSaga.start(newOrder(), instant);
        fulfilments.save(fulfilment);
        return fulfilment.orderId();
    }

    private static Order newOrder() {
        return Order.place(OrderId.newId(), new CustomerId(UUID.randomUUID()),
                List.of(new OrderLine("MUG-1", 2, 1200)), NOW);
    }
}
```

**Through the broker.** The test plays the participants: it reads their
command topics and publishes their replies. Declare their topics in
`TestcontainersConfiguration`, since no one else creates them in the
tests (a missing topic fills the log with warnings):

```java
    // Topics owned by the inventory and payment services, which this service sends to and reads from.

    @Bean
    NewTopic stockEvents() {
        return TopicBuilder.name(Destinations.STOCK_EVENTS).partitions(1).build();
    }
```

and the same for `PAYMENT_EVENTS`, `STOCK_COMMANDS` and
`PAYMENT_COMMANDS`.

`NewTopic` is `org.apache.kafka.clients.admin.NewTopic` and
`TopicBuilder` is `org.springframework.kafka.config.TopicBuilder`. The
first test runs the failing path with its compensation, and a duplicate
reply sent as a new message, which must be processed (its inbox row
exists) and change nothing. The second cancels the order between two
steps, and the success that arrives later is compensated. The third
cancels it while the transaction of the last reply is open; it passes
with and without a version in the aggregate, since the saga ends the
same. They read the
order through `GetOrderQuery`; a project without a query port for the
aggregate reads its table with `JdbcClient` instead:

```java
package <base package>;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.consumer.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the fulfilment saga through Kafka: the placed order starts it, and the test plays the inventory and payment
 * services by reading their command topics and publishing their replies.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderFulfilmentIntegrationTest {

    private static final String RESERVE_STOCK = "io.github.corobo.shop.inventory.reserve-stock.v1";
    private static final String STOCK_RESERVED = "io.github.corobo.shop.inventory.stock-reserved.v1";
    private static final String RELEASE_STOCK = "io.github.corobo.shop.inventory.release-stock.v1";
    private static final String CHARGE_PAYMENT = "io.github.corobo.shop.payments.charge-payment.v1";
    private static final String PAYMENT_CHARGED = "io.github.corobo.shop.payments.payment-charged.v1";
    private static final String PAYMENT_DECLINED = "io.github.corobo.shop.payments.payment-declined.v1";
    private static final String REFUND_PAYMENT = "io.github.corobo.shop.payments.refund-payment.v1";

    @Autowired
    PlaceOrderUseCase placeOrder;

    @Autowired
    CancelOrderUseCase cancelOrder;

    @Autowired
    HandlePaymentReplyUseCase paymentReply;

    @Autowired
    GetOrderQuery getOrder;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcClient jdbc;

    @Test
    void aDeclinedPaymentReleasesTheStockAndCancelsTheOrderOnce() throws Exception {
        try (var commands = consumers.createConsumer("declined-payment-test", null)) {
            commands.subscribe(List.of(Destinations.STOCK_COMMANDS, Destinations.PAYMENT_COMMANDS));
            var received = new ArrayList<EventEnvelope>();
            var id = chargingPayment(commands, received);
            assertThat(received.get(1).data().get("amountCents").asLong()).isEqualTo(2400);

            reply(Destinations.PAYMENT_EVENTS, PAYMENT_DECLINED, id);
            awaitCommands(commands, id, received, RESERVE_STOCK, CHARGE_PAYMENT, RELEASE_STOCK);
            awaitCancelled(id);

            // A second decline, a new message with the same meaning, is processed and changes nothing.
            var again = reply(Destinations.PAYMENT_EVENTS, PAYMENT_DECLINED, id);
            await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.sql(
                    "select count(*) from inbox_event where event_id = :id").param("id", again)
                    .query(Long.class).single() == 1);
            poll(commands, id, received);
            assertThat(received).hasSize(3);
        }
    }

    @Test
    void anOrderCancelledWhileThePaymentIsChargedIsRefundedWhenTheAnswerArrives() throws Exception {
        try (var commands = consumers.createConsumer("late-payment-test", null)) {
            commands.subscribe(List.of(Destinations.STOCK_COMMANDS, Destinations.PAYMENT_COMMANDS));
            var received = new ArrayList<EventEnvelope>();
            var id = chargingPayment(commands, received);

            cancelOrder.cancel(new CancelOrderCommand(id));
            awaitCommands(commands, id, received, RESERVE_STOCK, CHARGE_PAYMENT, RELEASE_STOCK);

            reply(Destinations.PAYMENT_EVENTS, PAYMENT_CHARGED, id);
            awaitCommands(commands, id, received, RESERVE_STOCK, CHARGE_PAYMENT, RELEASE_STOCK, REFUND_PAYMENT);
        }
    }

    @Test
    void anOrderCancelledDuringTheLastReplyEndsWithEverythingUndone() throws Exception {
        try (var commands = consumers.createConsumer("cancelled-order-test", null)) {
            commands.subscribe(List.of(Destinations.STOCK_COMMANDS, Destinations.PAYMENT_COMMANDS));
            var received = new ArrayList<EventEnvelope>();
            var id = chargingPayment(commands, received);
            var charged = new PaymentReplyCommand(id, true);

            try {
                transaction.executeWithoutResult(status -> {
                    paymentReply.handle(charged);
                    CompletableFuture.runAsync(() -> cancelOrder.cancel(new CancelOrderCommand(id))).join();
                });
            } catch (OptimisticLockingFailureException exception) {
                paymentReply.handle(charged); // as the listener does
            }

            awaitCommands(commands, id, received, RESERVE_STOCK, CHARGE_PAYMENT, RELEASE_STOCK, REFUND_PAYMENT);
            awaitCancelled(id);
        }
    }

    private OrderId chargingPayment(Consumer<String, String> commands, List<EventEnvelope> received) throws Exception {
        var id = placeOrder.place(new PlaceOrderCommand(new CustomerId(UUID.randomUUID()),
                List.of(new OrderLine("MUG-1", 2, 1200))));
        awaitCommands(commands, id, received, RESERVE_STOCK);
        reply(Destinations.STOCK_EVENTS, STOCK_RESERVED, id);
        awaitCommands(commands, id, received, RESERVE_STOCK, CHARGE_PAYMENT);
        return id;
    }

    private String reply(String topic, String type, OrderId id) throws Exception {
        // The participant's own aggregate is the subject; the order id travels in the payload.
        var envelope = EventEnvelope.of("/test", type, UUID.randomUUID().toString(), Instant.now(),
                json.createObjectNode().put("orderId", id.value().toString()));
        kafka.send(topic, id.value().toString(), json.writeValueAsString(envelope)).get();
        return envelope.id();
    }

    private void awaitCancelled(OrderId id) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(getOrder.get(id.value()))
                .get().satisfies(order -> assertThat(order.status()).isEqualTo("CANCELLED")));
    }

    /** Waits for exactly these commands. Those of different topics may arrive in any order. */
    private void awaitCommands(Consumer<String, String> consumer, OrderId id, List<EventEnvelope> received,
            String... types) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            poll(consumer, id, received);
            assertThat(received).extracting(EventEnvelope::type).containsExactlyInAnyOrder(types);
        });
    }

    private void poll(Consumer<String, String> consumer, OrderId id, List<EventEnvelope> received) {
        for (var record : consumer.poll(Duration.ofMillis(500))) {
            if (record.key().equals(id.value().toString())) {
                received.add(json.readValue(record.value(), EventEnvelope.class));
            }
        }
    }
}
```

**Dead letters.** These tests do not send an unreadable message. If
the project has no test of the dead-letter path yet, add one as the
consumer add-on describes for its first listener.

## 9. AsyncAPI document

Add to `src/main/resources/asyncapi.yaml` one channel per topic the
saga reads or sends to, one `send` operation per command topic, one
`receive` operation per topic read and one message per command and per
reply. Here is one command and one reply of the inventory; every other
one is the same in its channel, its operation and its message, with a
schema of its own only when it carries more than the saga's id:

```yaml
channels:
  stockCommands:
    address: inventory.stock-commands
    description: Kafka topic owned by inventory-service. Record key is the order id.
    messages:
      reserveStockV1:
        $ref: '#/components/messages/reserveStockV1'
  stockEvents:
    address: inventory.stock-events
    description: >-
      Kafka topic owned by inventory-service: its replies to the stock commands. Messages this service cannot process
      go to inventory.stock-events.orders.dlt.
    messages:
      stockReservedV1:
        $ref: '#/components/messages/stockReservedV1'
operations:
  sendStockCommands:
    action: send
    channel:
      $ref: '#/channels/stockCommands'
    messages:
      - $ref: '#/channels/stockCommands/messages/reserveStockV1'
  receiveStockEvents:
    action: receive
    channel:
      $ref: '#/channels/stockEvents'
    messages:
      - $ref: '#/channels/stockEvents/messages/stockReservedV1'
  receiveOrderEvents:
    action: receive
    channel:
      $ref: '#/channels/orderEvents'
    messages:
      - $ref: '#/channels/orderEvents/messages/orderPlacedV1'
      - $ref: '#/channels/orderEvents/messages/orderCancelledV1'
components:
  messages:
    reserveStockV1:
      name: io.github.corobo.shop.inventory.reserve-stock.v1
      title: Reserve stock (v1)
      summary: Asks inventory-service to hold the products of an order.
      payload:
        allOf:
          - $ref: '#/components/schemas/envelope'
          - type: object
            properties:
              data:
                $ref: '#/components/schemas/reserveStockV1'
    stockReservedV1:
      name: io.github.corobo.shop.inventory.stock-reserved.v1
      title: Stock reserved (v1)
      summary: Reply of inventory-service. The payment is charged next, or the stock released if the order was cancelled.
      payload:
        allOf:
          - $ref: '#/components/schemas/envelope'
          - type: object
            properties:
              data:
                $ref: '#/components/schemas/orderReferenceV1'
  schemas:
    reserveStockV1:
      type: object
      required: [orderId, lines]
      properties:
        orderId: { type: string, format: uuid }
        lines:
          type: array
          items:
            type: object
            required: [sku, quantity]
            properties:
              sku: { type: string }
              quantity: { type: integer, format: int32 }
    orderReferenceV1:
      type: object
      description: The order a command or a reply is about. A reply may have more fields, which this service ignores.
      required: [orderId]
      properties:
        orderId: { type: string, format: uuid }
```

Then correct what was true while the service only published; a parser
does not notice these:

- `source` in the `envelope` schema loses its `const`, since the
  replies come from other services, and the `description` of `subject`
  no longer says that it is always this service's aggregate.
- `info.description` covers both directions, not only the service's own
  events.
- The description of the service's own channel says that this service
  reads it too, and names its dead-letter topic.
- The event of the success (`orderConfirmedV1`) is added to the channel
  and to its `send` operation, and the new reasons to the `enum` of
  `orderCancelledV1` and to the `summary` of its message.

## 10. Architecture rules

None is added. The rules of the base keep the saga and its commands
framework-free in the domain and the use cases away from the adapters;
the rules of the messaging add-ons keep Kafka in the messaging adapters
and the outbox in the outbound one. Run `ArchitectureTest`: if it fails,
a piece is in the wrong package.

## 11. Build

```bash
./mvnw -B verify
```

The build passes with the new tests, and the number of output lines
containing `WARN` is the same as before. The listener's retries of a
stale update log nothing at `WARN` while they succeed. The test of the
job leaves two `ERROR` lines.

## Without Python

Do the manifest steps of [manifest.md](manifest.md) by hand: check that
`[addons.messaging-publisher]` and `[addons.messaging-consumer]` exist
with `broker = "kafka"` and that `architecture.base` is `hexagonal`,
then append an empty `[addons.saga]` table at the end of `horreo.toml`.
