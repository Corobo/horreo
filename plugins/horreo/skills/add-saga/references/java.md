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

| Step | Command (to) | Success reply | Failure reply | Compensation on a later failure |
|---|---|---|---|---|
| Reserve stock | `reserve-stock.v1` (inventory) | `stock-reserved.v1` | `stock-unavailable.v1` | `release-stock.v1` |
| Charge payment | `charge-payment.v1` (payments) | `payment-charged.v1` | `payment-declined.v1` | none: it is the last step |

It starts when an order is placed (`order-placed.v1`, published by this
service), ends `COMPLETED` when the payment is charged, and ends
`CANCELLED`, cancelling the order, when the stock is unavailable or the
payment is declined (after releasing the stock).

| Base | Broker | Supported |
|---|---|---|
| `hexagonal` | `kafka` | Yes: the sections below |
| `hexagonal` | `rabbitmq` | No: not built yet. Say so and stop |
| others | | No. The catalog refuses them |

Built: this saga on a copy of `java-hexagonal-orders` (cqrs,
persistence, rest-api, a Kafka publisher with outbox, scheduled jobs)
with the pieces of `messaging-consumer` added for Kafka: 55 tests, no
warnings. An agent following this skill cold built a different saga
(authorize a payment, then allocate a shipment, voiding the
authorization if there is none) on another copy, after applying
`add-messaging-consumer` with nothing to consume: 65 tests, no
warnings. Neither is an example of the repository. An agent following
the skills cold also built this saga's shape (reserve stock, charge the
payment, release the stock) on a new project whose aggregate is
event-sourced, with a test of the listener's dead letters: 79 tests, no
warnings. That project is an example and CI builds it.

**Not built yet:** a success outcome that changes the aggregate
(section 3); the AsyncAPI entries (section 8); RabbitMQ; the `clean` and `onion` namings; a project
without `cqrs` (the inbound ports then go in the inbound ports package
itself, and the use cases in the use cases package); timeouts; changes
to the aggregate while the saga runs (a customer cancelling the order
between two steps); a saga started by a command instead of an event.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

**Listings.** They use the package names of `ports-and-adapters`, with
the `cqrs` sub-packages (`application.port.in.command`,
`application.usecase.command`); with another naming use the packages of
the same roles. They leave out the imports of the project's own classes
(`Order`, `OrderId`, `Outbox`, `EventEnvelope`, `Destinations` and so
on); add them. Where the project already has code of the same kind,
its habits win over the listings in everything that is not a rule of
this reference.

**Names.** For a saga `<Name>` (`OrderFulfilment`): the state machine
is `<Name>Saga`, its steps `<short name>Step`, its commands a sealed
`<short name>Command` with one record per command, the table
`<name>_saga` in snake case, the listener `<Name>Listener` with the
consumer name `<name>` in kebab case. The short name drops the
aggregate (`Fulfilment`).

**Contracts.** The type of the event that starts the saga is the one this
service already publishes: copy it from its adapter or `asyncapi.yaml`,
since the project may have a format of its own; the listings show the
default. Command types are `<receiver's base package>.<command>.v<major>`,
the command in kebab case and in the imperative (`reserve-stock`); the
receiver owns its command topic, `<receiver short name>.<aggregate>-commands`
(`inventory.stock-commands`). Replies are the participants' events,
named as in [java/messaging.md](java/messaging.md) and read from their
topics (`inventory.stock-events`). Use the names the user gave; propose
these when there are none, and say the participants must agree.

**Correlation.** The subject of a reply is the participant's own
aggregate (a payment, a reservation), as
[java/messaging.md](java/messaging.md) says, so the saga finds itself
by the **saga's id in the payload** of every message it reads
(`orderId`), starting event included. Agree that field with the
participants. The saga's own commands have the saga's id as subject:
they are about the order.

## 1. Consumer pieces that may be missing

The `messaging-consumer` add-on created the inbox table, `Inbox`,
`EventReader` and `InvalidEventException` in the inbound messaging
adapter. If it was applied with nothing to consume, the following may
still be missing; add each one that is not there.

- `spring.kafka.consumer.auto-offset-reset: earliest` and
  `messaging.consumer.retries: 2` in `application.yaml`.
- The error handler with dead letters, in `MessagingConfiguration` of
  the configuration package (create or add to it; show the diff):

```java
    private static final Logger log = LoggerFactory.getLogger(MessagingConfiguration.class);

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka,
            @Value("${messaging.consumer.retries:2}") int retries) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka, (record, exception) -> {
            log.error("Dead letter: {}-{}@{}", record.topic(), record.partition(), record.offset());
            return new TopicPartition(record.topic() + ".orders.dlt", -1);
        });
        var backOff = new ExponentialBackOff(1000, 2);
        backOff.setMaxAttempts(retries);
        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(InvalidEventException.class);
        handler.setBackOffFunction((record, exception) -> switch (exception) {
            // Wait for the database, however long it takes.
            case Exception _ when databaseOutage(exception) -> new FixedBackOff(1000, FixedBackOff.UNLIMITED_ATTEMPTS);
            // A value the domain refuses: it can never pass.
            case IllegalArgumentException _ -> new FixedBackOff(0, 0);
            default -> null; // the back-off above
        });
        // An outage is not counted: a failure of another kind after it gets its own retries.
        handler.setRetryListeners((record, exception, attempt) -> {
            if (databaseOutage(exception)) {
                handler.clearThreadStateFor(List.of(new TopicPartition(record.topic(), record.partition())));
            }
        });
        return handler;
    }

    /** The database cannot be reached (no transaction opens) or its disk is full (53100): no event can pass. */
    private static boolean databaseOutage(Throwable exception) {
        for (var cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof CannotCreateTransactionException
                    || cause instanceof SQLException sql && "53100".equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }
```

  `DefaultErrorHandler` and `DeadLetterPublishingRecoverer` are in
  `org.springframework.kafka.listener`, `TopicPartition` in
  `org.apache.kafka.common`, `ExponentialBackOff` and `FixedBackOff` in
  `org.springframework.util.backoff`, `CannotCreateTransactionException`
  in `org.springframework.transaction`, `SQLException` in `java.sql`,
  `List` in `java.util`. `.orders.dlt` is `.<service short name>.dlt`.
  `InvalidEventException` must be public for this class.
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
says, for example `V5__create_order_fulfilment_saga.sql`. One row per
saga instance, keyed by the saga's id; the columns are the data later
steps and compensations need, the current step and a version:

```sql
create table order_fulfilment_saga (
    order_id     uuid                     primary key,
    customer_id  uuid                     not null,
    amount_cents bigint                   not null check (amount_cents >= 0),
    step         varchar(32)              not null
        check (step in ('RESERVING_STOCK', 'CHARGING_PAYMENT', 'COMPLETED', 'CANCELLED')),
    version      bigint                   not null,
    started_at   timestamp with time zone not null,
    updated_at   timestamp with time zone not null
);
```

The `check` lists every step. The table has no foreign key to the
aggregate's table: the saga refers to it by id only.

Keep in the saga what later steps and compensations need: here the
customer and the amount for the payment, copied from the order when the
saga starts, so a reply needs only the saga's row. A list (the lines of
the order, for a command sent after the first reply) goes in a child
table written with the saga's first row; an agent following this
skill cold did that, and it built green. Loading the aggregate in the
reply's use case and passing it to the saga's method instead is
**not built yet**.

## 3. The domain

All in the domain package.

**The steps**, final ones last:

```java
package <base package>.domain;

/**
 * Where the fulfilment of an order stands. {@code COMPLETED} and {@code CANCELLED} are final.
 */
public enum FulfilmentStep {
    RESERVING_STOCK,
    CHARGING_PAYMENT,
    COMPLETED,
    CANCELLED
}
```

**The commands**: a sealed interface and one record per command,
including the compensations. They carry domain types and the saga's id:

```java
package <base package>.domain;

/**
 * A request the fulfilment of an order sends to another service.
 */
public sealed interface FulfilmentCommand permits ReserveStock, ChargePayment, ReleaseStock {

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
 * Asks payments to charge the customer the total of an order.
 */
public record ChargePayment(OrderId orderId, CustomerId customerId, long amountCents) implements FulfilmentCommand {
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

**The saga.** One method per reply. Each checks that the reply fits the
current step and returns `false` without changing anything if it does
not; otherwise it moves to the next step and records the commands to
send. Compensations are recorded in the method of the failure that
needs them. `start` takes the aggregate the process is about and
records the first command. `restore` rebuilds it from the stored row.
The version is that of the stored row, `0` for a new saga:

```java
package <base package>.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Saga that takes a placed order through the services that fulfil it: reserve the stock, then charge the payment.
 * If a step fails, the steps already done are compensated and the order is cancelled.
 *
 * <p>It decides what to ask next from each reply and records those requests as commands. A reply that does not fit
 * the current step (a duplicate, or one arriving after the saga ended) changes nothing.
 */
public final class OrderFulfilmentSaga {

    private final OrderId orderId;
    private final CustomerId customerId;
    private final long amountCents;
    private final Instant startedAt;
    private FulfilmentStep step;
    private Instant updatedAt;
    private final long version;
    private final List<FulfilmentCommand> commands = new ArrayList<>();

    private OrderFulfilmentSaga(OrderId orderId, CustomerId customerId, long amountCents, Instant startedAt,
            FulfilmentStep step, Instant updatedAt, long version) {
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.amountCents = amountCents;
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt");
        this.step = Objects.requireNonNull(step, "step");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        this.version = version;
    }

    /**
     * Starts fulfilling a placed order: asks the inventory to reserve its lines.
     */
    public static OrderFulfilmentSaga start(Order order, Instant now) {
        var fulfilment = new OrderFulfilmentSaga(order.id(), order.customerId(), order.totalCents(), now,
                FulfilmentStep.RESERVING_STOCK, now, 0);
        fulfilment.commands.add(new ReserveStock(order.id(), order.lines()));
        return fulfilment;
    }

    /**
     * Rebuilds a fulfilment from stored state. No rule is checked again and no command is recorded.
     */
    public static OrderFulfilmentSaga restore(OrderId orderId, CustomerId customerId, long amountCents, Instant startedAt,
            FulfilmentStep step, Instant updatedAt, long version) {
        return new OrderFulfilmentSaga(orderId, customerId, amountCents, startedAt, step, updatedAt, version);
    }

    /**
     * The stock is held: charge the customer. Returns whether the reply was applied.
     */
    public boolean stockReserved(Instant now) {
        if (step != FulfilmentStep.RESERVING_STOCK) {
            return false;
        }
        moveTo(FulfilmentStep.CHARGING_PAYMENT, now);
        commands.add(new ChargePayment(orderId, customerId, amountCents));
        return true;
    }

    /**
     * The stock could not be held: nothing to compensate, the order is cancelled. Returns whether the reply was
     * applied.
     */
    public boolean stockUnavailable(Instant now) {
        if (step != FulfilmentStep.RESERVING_STOCK) {
            return false;
        }
        moveTo(FulfilmentStep.CANCELLED, now);
        return true;
    }

    /**
     * The customer was charged: the order is fulfilled. Returns whether the reply was applied.
     */
    public boolean paymentCharged(Instant now) {
        if (step != FulfilmentStep.CHARGING_PAYMENT) {
            return false;
        }
        moveTo(FulfilmentStep.COMPLETED, now);
        return true;
    }

    /**
     * The payment was declined: release the reserved stock, and the order is cancelled. Returns whether the reply was
     * applied.
     */
    public boolean paymentDeclined(Instant now) {
        if (step != FulfilmentStep.CHARGING_PAYMENT) {
            return false;
        }
        moveTo(FulfilmentStep.CANCELLED, now);
        commands.add(new ReleaseStock(orderId));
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

    private void moveTo(FulfilmentStep next, Instant now) {
        step = next;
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

**The outcome on success matters too.** If other code acts on the
aggregate's state, the saga's success must change that state: an order
left `PENDING` after a completed fulfilment would later be cancelled by
the job that expires unpaid orders. Ask, and add the operation to the
aggregate (`confirm`) with its event, applied by the use case of the
last reply. The listings below change nothing on success, because
building them did not cover this; see *Not built yet*.

If the outcome on failure changes this service's aggregate (cancelling
the order), the aggregate needs a way to say why: here two new
`CancellationReason` values, `STOCK_UNAVAILABLE` and `PAYMENT_DECLINED`
(show the diff of the enum). Check that nothing maps the enum
exhaustively in a way that would now fail, such as a database `check`
on the reason. If a published event carries the value (the reason of
`order-cancelled.v1`), its consumers will see new values: add them to
the enum of the AsyncAPI document and tell the user.

## 4. The application

**Inbound ports**, in the command side of the inbound ports: one to
start the saga and one per participant's replies, each with its
command record. A participant's replies become one record with the
outcome:

```java
package <base package>.application.port.in.command;

import java.util.Objects;

public record StartOrderFulfilmentCommand(OrderId orderId) {

    public StartOrderFulfilmentCommand {
        Objects.requireNonNull(orderId, "orderId");
    }
}
```
```java
package <base package>.application.port.in.command;

/**
 * Starts fulfilling a placed order. Starting it again does nothing.
 */
public interface StartOrderFulfilmentUseCase {

    void start(StartOrderFulfilmentCommand command);
}
```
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
```java
package <base package>.application.port.in.command;

import java.util.Objects;

/**
 * The payment service's answer to a charge: charged or declined.
 */
public record PaymentReplyCommand(OrderId orderId, boolean charged) {

    public PaymentReplyCommand {
        Objects.requireNonNull(orderId, "orderId");
    }
}
```
```java
package <base package>.application.port.in.command;

/**
 * Moves the fulfilment of an order on after the payment service answered.
 */
public interface HandlePaymentReplyUseCase {

    void handle(PaymentReplyCommand command);
}
```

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
that can no longer go through the process (an order cancelled before
the saga starts) is skipped. Each reply use case loads the saga, applies
the reply, stops if it was not applied, saves, sends the commands and
applies the outcome to the aggregate. A reply for a saga this service
does not run is ignored. **Known limit:** starting looks for the saga
and then saves it. The inbox keeps two deliveries of one message apart,
but two different messages that start the same saga at the same moment
would both find none, and the second would fail on the primary key and
be left to the listener's retry. That was not tried:

```java
package <base package>.application.usecase.command;

import java.time.Clock;

/**
 * Starts the fulfilment of a placed order, once. An order cancelled before it starts is not fulfilled.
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
        if (order.status() == OrderStatus.CANCELLED) {
            return;
        }
        var fulfilment = OrderFulfilmentSaga.start(order, clock.instant());
        fulfilments.save(fulfilment);
        commands.send(fulfilment.pullCommands());
    }
}
```
```java
package <base package>.application.usecase.command;

import java.time.Clock;

/**
 * Applies the answer of the inventory to the fulfilment of an order, sends what it asks for next and cancels the order
 * if the fulfilment failed. A reply that does not fit the current step, or for an order this service is not
 * fulfilling, changes nothing.
 */
public class HandleStockReplyService implements HandleStockReplyUseCase {

    private final OrderFulfilmentSagaRepository fulfilments;
    private final FulfilmentCommandSender commands;
    private final OrderRepository orders;
    private final OrderEventPublisher events;
    private final Clock clock;

    public HandleStockReplyService(OrderFulfilmentSagaRepository fulfilments, FulfilmentCommandSender commands,
            OrderRepository orders, OrderEventPublisher events, Clock clock) {
        this.fulfilments = fulfilments;
        this.commands = commands;
        this.orders = orders;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void handle(StockReplyCommand command) {
        var found = fulfilments.findByOrderId(command.orderId());
        if (found.isEmpty()) {
            return;
        }
        var fulfilment = found.get();
        var now = clock.instant();
        var applied = command.reserved() ? fulfilment.stockReserved(now) : fulfilment.stockUnavailable(now);
        if (!applied) {
            return;
        }
        fulfilments.save(fulfilment);
        commands.send(fulfilment.pullCommands());
        if (fulfilment.step() == FulfilmentStep.CANCELLED) {
            var order = orders.findById(command.orderId())
                    .orElseThrow(() -> new OrderNotFoundException(command.orderId()));
            if (order.status() != OrderStatus.CANCELLED) {
                order.cancel(CancellationReason.STOCK_UNAVAILABLE, now);
                orders.save(order);
                events.publish(order.pullEvents());
            }
        }
    }
}
```
```java
package <base package>.application.usecase.command;

import java.time.Clock;

/**
 * Applies the answer of the payment service to the fulfilment of an order, sends what it asks for next and cancels the order
 * if the fulfilment failed. A reply that does not fit the current step, or for an order this service is not
 * fulfilling, changes nothing.
 */
public class HandlePaymentReplyService implements HandlePaymentReplyUseCase {

    private final OrderFulfilmentSagaRepository fulfilments;
    private final FulfilmentCommandSender commands;
    private final OrderRepository orders;
    private final OrderEventPublisher events;
    private final Clock clock;

    public HandlePaymentReplyService(OrderFulfilmentSagaRepository fulfilments, FulfilmentCommandSender commands,
            OrderRepository orders, OrderEventPublisher events, Clock clock) {
        this.fulfilments = fulfilments;
        this.commands = commands;
        this.orders = orders;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void handle(PaymentReplyCommand command) {
        var found = fulfilments.findByOrderId(command.orderId());
        if (found.isEmpty()) {
            return;
        }
        var fulfilment = found.get();
        var now = clock.instant();
        var applied = command.charged() ? fulfilment.paymentCharged(now) : fulfilment.paymentDeclined(now);
        if (!applied) {
            return;
        }
        fulfilments.save(fulfilment);
        commands.send(fulfilment.pullCommands());
        if (fulfilment.step() == FulfilmentStep.CANCELLED) {
            var order = orders.findById(command.orderId())
                    .orElseThrow(() -> new OrderNotFoundException(command.orderId()));
            if (order.status() != OrderStatus.CANCELLED) {
                order.cancel(CancellationReason.PAYMENT_DECLINED, now);
                orders.save(order);
                events.publish(order.pullEvents());
            }
        }
    }
}
```

Changing the aggregate is guarded (`if (order.status() != OrderStatus.CANCELLED)`)
instead of letting its exception roll back the reply: a failure there
would leave the reply to be retried and dead-lettered.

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
the starting event and the topics of the replies. It reads only the
saga's id from each payload, with one record for all of them, and only
for the types the saga handles, so other events of the same topics are
ignored whatever their shape:

```java
package <base package>.infrastructure.adapter.in.messaging;

import java.util.UUID;

/**
 * The part of each event the fulfilment listener reads: the order it is about. The placed order and every reply of
 * the inventory and payment services carry it as {@code orderId}; their other fields are ignored.
 */
record OrderReferenceV1(UUID orderId) {
}
```
```java
package <base package>.infrastructure.adapter.in.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Drives the fulfilment of orders: starts it when an order is placed and moves it on with each reply of the
 * inventory and payment services, each message once. Every one of them carries the order id in its payload.
 */
@Component
class OrderFulfilmentListener {

    static final String CONSUMER = "order-fulfilment";
    static final String ORDER_PLACED = "<base package>.order-placed.v1";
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

    OrderFulfilmentListener(EventReader reader, Inbox inbox, TransactionTemplate transaction,
            StartOrderFulfilmentUseCase start, HandleStockReplyUseCase stockReply,
            HandlePaymentReplyUseCase paymentReply) {
        this.reader = reader;
        this.inbox = inbox;
        this.transaction = transaction;
        this.start = start;
        this.stockReply = stockReply;
        this.paymentReply = paymentReply;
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
                default -> log.debug("Ignoring event type {}", envelope.type());
            }
        });
    }

    private OrderId orderId(EventEnvelope envelope) {
        var reference = reader.payload(envelope, OrderReferenceV1.class);
        if (reference.orderId() == null) {
            throw new InvalidEventException("No order id in " + envelope.type(), null);
        }
        return new OrderId(reference.orderId());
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
```java
package <base package>.infrastructure.adapter.out.messaging;

import java.util.UUID;

/**
 * Payload of {@code io.github.corobo.shop.payments.charge-payment.v1}.
 */
record ChargePaymentV1(UUID orderId, UUID customerId, long amountCents) {

    static ChargePaymentV1 from(ChargePayment command) {
        return new ChargePaymentV1(command.orderId().value(), command.customerId().value(), command.amountCents());
    }
}
```
```java
package <base package>.infrastructure.adapter.out.messaging;

import java.util.UUID;

/**
 * Payload of {@code io.github.corobo.shop.inventory.release-stock.v1}.
 */
record ReleaseStockV1(UUID orderId) {

    static ReleaseStockV1 from(ReleaseStock command) {
        return new ReleaseStockV1(command.orderId().value());
    }
}
```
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
was loaded with, or it fails:

```java
package <base package>.infrastructure.adapter.out.persistence;

import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Stores the state of each fulfilment in one row, with a version: saving a fulfilment whose row changed since it was
 * loaded fails, so two replies handled at the same time cannot both move it on.
 */
@Component
class OrderFulfilmentSagaJdbcAdapter implements OrderFulfilmentSagaRepository {

    private final JdbcClient jdbc;

    OrderFulfilmentSagaJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(OrderFulfilmentSaga fulfilment) {
        if (fulfilment.version() == 0) {
            jdbc.sql("""
                    insert into order_fulfilment_saga (order_id, customer_id, amount_cents, step, version, started_at, updated_at)
                    values (:orderId, :customerId, :amountCents, :step, 1, :startedAt, :updatedAt)
                    """)
                    .param("orderId", fulfilment.orderId().value())
                    .param("customerId", fulfilment.customerId().value())
                    .param("amountCents", fulfilment.amountCents())
                    .param("step", fulfilment.step().name())
                    .param("startedAt", Timestamp.from(fulfilment.startedAt()))
                    .param("updatedAt", Timestamp.from(fulfilment.updatedAt()))
                    .update();
            return;
        }
        var updated = jdbc.sql("""
                update order_fulfilment_saga set step = :step, updated_at = :updatedAt, version = version + 1
                where order_id = :orderId and version = :version
                """)
                .param("step", fulfilment.step().name())
                .param("updatedAt", Timestamp.from(fulfilment.updatedAt()))
                .param("orderId", fulfilment.orderId().value())
                .param("version", fulfilment.version())
                .update();
        if (updated == 0) {
            throw new OptimisticLockingFailureException(
                    "Fulfilment of order %s changed after version %d".formatted(fulfilment.orderId().value(),
                            fulfilment.version()));
        }
    }

    @Override
    public Optional<OrderFulfilmentSaga> findByOrderId(OrderId orderId) {
        return jdbc.sql("""
                select order_id, customer_id, amount_cents, step, version, started_at, updated_at
                from order_fulfilment_saga where order_id = :orderId
                """)
                .param("orderId", orderId.value())
                .query((row, number) -> OrderFulfilmentSaga.restore(
                        new OrderId(row.getObject("order_id", UUID.class)),
                        new CustomerId(row.getObject("customer_id", UUID.class)), row.getLong("amount_cents"),
                        row.getTimestamp("started_at").toInstant(), FulfilmentStep.valueOf(row.getString("step")),
                        row.getTimestamp("updated_at").toInstant(), row.getLong("version")))
                .optional();
    }
}
```

An `OptimisticLockingFailureException` rolls back the reply; the
listener's error handler retries it, the saga is loaded again, and a
reply that no longer fits is ignored.

## 6. Wiring

Register the use cases in `UseCaseConfiguration`, as
[java/use-case-wiring.md](java/use-case-wiring.md) says, all three with
`readWrite` (show the diff):

```java
    @Bean
    StartOrderFulfilmentUseCase startOrderFulfilmentUseCase(OrderRepository orders,
            OrderFulfilmentSagaRepository fulfilments, FulfilmentCommandSender commands, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(StartOrderFulfilmentUseCase.class,
                new StartOrderFulfilmentService(orders, fulfilments, commands, clock), transactions);
    }

    @Bean
    HandleStockReplyUseCase handleStockReplyUseCase(OrderFulfilmentSagaRepository fulfilments,
            FulfilmentCommandSender commands, OrderRepository orders, OrderEventPublisher events, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(HandleStockReplyUseCase.class,
                new HandleStockReplyService(fulfilments, commands, orders, events, clock), transactions);
    }

    @Bean
    HandlePaymentReplyUseCase handlePaymentReplyUseCase(OrderFulfilmentSagaRepository fulfilments,
            FulfilmentCommandSender commands, OrderRepository orders, OrderEventPublisher events, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(HandlePaymentReplyUseCase.class,
                new HandlePaymentReplyService(fulfilments, commands, orders, events, clock), transactions);
    }
```

Add a dead-letter topic for each topic the listener reads, in
`MessagingConfiguration`:

```java
    @Bean
    NewTopic orderEventsDeadLetters() {
        return TopicBuilder.name(Destinations.ORDER_EVENTS + ".orders.dlt").partitions(1).build();
    }

    @Bean
    NewTopic stockEventsDeadLetters() {
        return TopicBuilder.name(Destinations.STOCK_EVENTS + ".orders.dlt").partitions(1).build();
    }

    @Bean
    NewTopic paymentEventsDeadLetters() {
        return TopicBuilder.name(Destinations.PAYMENT_EVENTS + ".orders.dlt").partitions(1).build();
    }
```

## 7. Tests

**The state machine**, a unit test next to the saga in the test
sources. Every path, and a reply that does not fit the step:

```java
package <base package>.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderFulfilmentSagaTest {

    private static final Instant NOW = Instant.parse("2026-11-26T10:00:00Z");
    private static final List<OrderLine> LINES = List.of(new OrderLine("MUG-1", 2, 1200));

    private final Order order = Order.place(OrderId.newId(), new CustomerId(UUID.randomUUID()), LINES, NOW);

    @Test
    void startingAsksTheInventoryToReserveTheLines() {
        var fulfilment = OrderFulfilmentSaga.start(order, NOW);

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.RESERVING_STOCK);
        assertThat(fulfilment.pullCommands()).containsExactly(new ReserveStock(order.id(), LINES));
    }

    @Test
    void reservedStockIsFollowedByChargingTheTotal() {
        var fulfilment = started();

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
        assertThat(fulfilment.pullCommands()).isEmpty();
    }

    @Test
    void aDeclinedPaymentReleasesTheStockAndCancels() {
        var fulfilment = charging();

        assertThat(fulfilment.paymentDeclined(NOW)).isTrue();

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.CANCELLED);
        assertThat(fulfilment.pullCommands()).containsExactly(new ReleaseStock(order.id()));
    }

    @Test
    void unavailableStockCancelsWithNothingToCompensate() {
        var fulfilment = started();

        assertThat(fulfilment.stockUnavailable(NOW)).isTrue();

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.CANCELLED);
        assertThat(fulfilment.pullCommands()).isEmpty();
    }

    @Test
    void aReplyThatDoesNotFitTheStepChangesNothing() {
        var fulfilment = charging();

        assertThat(fulfilment.stockReserved(NOW)).isFalse();
        assertThat(fulfilment.stockUnavailable(NOW)).isFalse();
        fulfilment.paymentDeclined(NOW);
        fulfilment.pullCommands();

        assertThat(fulfilment.paymentDeclined(NOW)).isFalse();
        assertThat(fulfilment.paymentCharged(NOW)).isFalse();
        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.CANCELLED);
        assertThat(fulfilment.pullCommands()).isEmpty();
    }

    private OrderFulfilmentSaga started() {
        var fulfilment = OrderFulfilmentSaga.start(order, NOW);
        fulfilment.pullCommands();
        return fulfilment;
    }

    private OrderFulfilmentSaga charging() {
        var fulfilment = started();
        fulfilment.stockReserved(NOW);
        fulfilment.pullCommands();
        return fulfilment;
    }
}
```

**Fakes** of the two outbound ports, next to the existing fakes of the
use case tests:

```java
package <base package>.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Fake of {@link OrderFulfilmentSagaRepository} for use case tests.
 */
public class InMemoryOrderFulfilmentSagaRepository implements OrderFulfilmentSagaRepository {

    private final Map<OrderId, OrderFulfilmentSaga> fulfilments = new LinkedHashMap<>();

    @Override
    public void save(OrderFulfilmentSaga fulfilment) {
        fulfilments.put(fulfilment.orderId(), fulfilment);
    }

    @Override
    public Optional<OrderFulfilmentSaga> findByOrderId(OrderId orderId) {
        return Optional.ofNullable(fulfilments.get(orderId));
    }
}
```
```java
package <base package>.application;

import java.util.ArrayList;
import java.util.List;

/**
 * Fake of {@link FulfilmentCommandSender} for use case tests: it keeps what was sent.
 */
public class RecordingFulfilmentCommandSender implements FulfilmentCommandSender {

    private final List<FulfilmentCommand> sent = new ArrayList<>();

    @Override
    public void send(List<FulfilmentCommand> commands) {
        sent.addAll(commands);
    }

    public List<FulfilmentCommand> sent() {
        return List.copyOf(sent);
    }
}
```

**Use cases**, with the fakes. At least: starting once, skipping an
aggregate that cannot go through the process, each outcome of each
participant, and a second reply that changes nothing. The tests of the
start and of the last participant:

```java
package <base package>.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StartOrderFulfilmentServiceTest {

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    private final InMemoryOrderFulfilmentSagaRepository fulfilments = new InMemoryOrderFulfilmentSagaRepository();
    private final RecordingFulfilmentCommandSender commands = new RecordingFulfilmentCommandSender();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);
    private final StartOrderFulfilmentService service =
            new StartOrderFulfilmentService(orders, fulfilments, commands, clock);

    @Test
    void startsOnceAndAsksForTheStock() {
        var order = placed();

        service.start(new StartOrderFulfilmentCommand(order.id()));
        service.start(new StartOrderFulfilmentCommand(order.id()));

        assertThat(fulfilments.findByOrderId(order.id())).get().extracting(f -> f.step())
                .isEqualTo(FulfilmentStep.RESERVING_STOCK);
        assertThat(commands.sent()).singleElement().isInstanceOf(ReserveStock.class);
    }

    @Test
    void anOrderCancelledBeforeItStartsIsNotFulfilled() {
        var order = placed();
        order.cancel(CancellationReason.CUSTOMER_REQUEST, clock.instant());
        orders.save(order);

        service.start(new StartOrderFulfilmentCommand(order.id()));

        assertThat(fulfilments.findByOrderId(order.id())).isEmpty();
        assertThat(commands.sent()).isEmpty();
    }

    private Order placed() {
        var order = Order.place(OrderId.newId(), new CustomerId(UUID.randomUUID()),
                List.of(new OrderLine("MUG-1", 1, 1200)), clock.instant());
        orders.save(order);
        order.pullEvents();
        return order;
    }
}
```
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
    private final HandlePaymentReplyService service =
            new HandlePaymentReplyService(fulfilments, commands, orders, events, clock);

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
    void aChargedPaymentCompletesWithoutTouchingTheOrder() {
        var order = chargingPayment();

        service.handle(new PaymentReplyCommand(order.id(), true));

        assertThat(fulfilments.findByOrderId(order.id())).get().extracting(OrderFulfilmentSaga::step)
                .isEqualTo(FulfilmentStep.COMPLETED);
        assertThat(commands.sent()).isEmpty();
        assertThat(orders.findById(order.id())).get().extracting(Order::status).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void aReplyForAnOrderThisServiceIsNotFulfillingIsIgnored() {
        service.handle(new PaymentReplyCommand(OrderId.newId(), true));

        assertThat(commands.sent()).isEmpty();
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

Write the test of every other participant's use case the same way
(`HandleStockReplyServiceTest` for the inventory): it is not listed
here, and was not in the spike either.

**The saga's state**, against PostgreSQL:

```java
package <base package>.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
@Import({TestcontainersConfiguration.class, OrderFulfilmentSagaJdbcAdapter.class})
class OrderFulfilmentSagaJdbcAdapterTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    OrderFulfilmentSagaRepository fulfilments;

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

    @Bean
    NewTopic paymentEvents() {
        return TopicBuilder.name(Destinations.PAYMENT_EVENTS).partitions(1).build();
    }

    @Bean
    NewTopic stockCommands() {
        return TopicBuilder.name(Destinations.STOCK_COMMANDS).partitions(1).build();
    }

    @Bean
    NewTopic paymentCommands() {
        return TopicBuilder.name(Destinations.PAYMENT_COMMANDS).partitions(1).build();
    }
```

`NewTopic` is `org.apache.kafka.clients.admin.NewTopic` and
`TopicBuilder` is `org.springframework.kafka.config.TopicBuilder`. The
test runs the failing path with its compensation, and a duplicate reply
sent as a new message, which must be processed (its inbox row exists)
and change nothing. It reads the order through `GetOrderQuery`; a
project without a query port for the aggregate reads its table with
`JdbcClient` instead:

```java
package <base package>;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.consumer.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the fulfilment saga through Kafka: the placed order starts it, and the test plays the inventory and payment
 * services by reading their command topics and publishing their replies.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderFulfilmentIntegrationTest {

    @Autowired
    PlaceOrderUseCase placeOrder;

    @Autowired
    GetOrderQuery getOrder;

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
        try (var commands = consumers.createConsumer("fulfilment-test", null)) {
            commands.subscribe(List.of(Destinations.STOCK_COMMANDS, Destinations.PAYMENT_COMMANDS));
            var id = placeOrder.place(new PlaceOrderCommand(new CustomerId(UUID.randomUUID()),
                    List.of(new OrderLine("MUG-1", 2, 1200))));
            var received = new ArrayList<EventEnvelope>();

            awaitCommands(commands, id, received, "io.github.corobo.shop.inventory.reserve-stock.v1");
            reply(Destinations.STOCK_EVENTS, "io.github.corobo.shop.inventory.stock-reserved.v1", id);
            awaitCommands(commands, id, received, "io.github.corobo.shop.inventory.reserve-stock.v1",
                    "io.github.corobo.shop.payments.charge-payment.v1");
            assertThat(received.get(1).data().get("amountCents").asLong()).isEqualTo(2400);

            reply(Destinations.PAYMENT_EVENTS, "io.github.corobo.shop.payments.payment-declined.v1", id);
            awaitCommands(commands, id, received, "io.github.corobo.shop.inventory.reserve-stock.v1",
                    "io.github.corobo.shop.payments.charge-payment.v1",
                    "io.github.corobo.shop.inventory.release-stock.v1");
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(getOrder.get(id.value()))
                    .get().satisfies(order -> assertThat(order.status()).isEqualTo("CANCELLED")));

            // A second decline, a new message with the same meaning, is processed and changes nothing.
            var again = reply(Destinations.PAYMENT_EVENTS, "io.github.corobo.shop.payments.payment-declined.v1", id);
            await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.sql(
                    "select count(*) from inbox_event where event_id = :id").param("id", again)
                    .query(Long.class).single() == 1);
            poll(commands, id, received);
            assertThat(received).hasSize(3);
        }
    }

    private String reply(String topic, String type, OrderId id) throws Exception {
        // The participant's own aggregate is the subject; the order id travels in the payload.
        var envelope = EventEnvelope.of("/test", type, UUID.randomUUID().toString(), Instant.now(),
                json.createObjectNode().put("orderId", id.value().toString()));
        kafka.send(topic, id.value().toString(), json.writeValueAsString(envelope)).get();
        return envelope.id();
    }

    private void awaitCommands(Consumer<String, String> consumer, OrderId id, List<EventEnvelope> received,
            String... types) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            poll(consumer, id, received);
            assertThat(received).extracting(EventEnvelope::type).containsExactly(types);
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

## 8. AsyncAPI document

Add to `src/main/resources/asyncapi.yaml`, as
[java/messaging.md](java/messaging.md) shows: one channel per topic the
saga reads or sends to, one `send` operation per command topic and one
`receive` operation per topic read, and one message per command and
per reply type. The replies' `source` is the participant
(`/payments-service`), not this service. Describe the dead-letter
topics in the description of the channel they belong to.

## 9. Architecture rules

None is added. The rules of the base keep the saga and its commands
framework-free in the domain and the use cases away from the adapters;
the rules of the messaging add-ons keep Kafka in the messaging adapters
and the outbox in the outbound one. Run `ArchitectureTest`: if it fails,
a piece is in the wrong package.

## 10. Build

```bash
./mvnw -B verify
```

The build passes with the new tests, and the number of output lines
containing `WARN` is the same as before. The listener's retries of a
stale update log nothing at `WARN` while they succeed.

## Without Python

Do the manifest steps of [manifest.md](manifest.md) by hand: check that
`[addons.messaging-publisher]` and `[addons.messaging-consumer]` exist
with `broker = "kafka"` and that `architecture.base` is `hexagonal`,
then append an empty `[addons.saga]` table at the end of `horreo.toml`.
