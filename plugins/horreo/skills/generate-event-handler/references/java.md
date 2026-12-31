# Generating an event handler in a Java project

How a project reacts to one more event in each base. The inbox table,
`Inbox`, `EventReader`, `InvalidEventException`, the envelope and the
retry setup were created by the `messaging-consumer` add-on; this skill
adds one event to them. Names, the envelope and the contract document
are described in [java/messaging.md](java/messaging.md); package layouts
in [java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` from the manifest. In the
examples, `coupons-service` reacts to `order-cancelled.v1` from
`orders-service` by releasing the coupon the order used, through an
existing `ReleaseCoupon` use case.

What this skill writes on each base, for an event from another service:

| Base | Listener | Calls | Consumer identity |
|---|---|---|---|
| `hexagonal` | One per source, `<Source>EventsListener`, in `<inbound adapters>.messaging` | Inbound ports | The source |
| `layered` | One per source, in `messaging.listener` | Services | The source |
| `vertical-slice` | One per feature, `<Feature>Listener`, in the feature | The feature's handler | The feature |
| `modular-monolith` | As the module's base says, inside the module | As the module's base says | Starts with the module |

Section 6 covers the other origin in a `modular-monolith`: a public
event of another module.

Built:

- in `hexagonal` with Kafka, a listener for a new source, cold, the first
  of a project that had nothing to consume before; with `cqrs` and
  without it, a second event of its source and a listener for a second
  source next to it; with `cqrs`, a model kept by two events of another
  service, a command that decides with it, and, cold, the reaction to an
  event that only fed a projection;
- in `hexagonal` with RabbitMQ and `cqrs`, a listener for a new source, a
  second event of it and a listener for a second source, also cold; and,
  cold, the reaction to an event that only fed a projection and the first
  listener of a project that had nothing to consume before and does not
  publish;
- in `vertical-slice`, with Kafka and, cold, with RabbitMQ (a second
  feature with its own queue, on a source the project did not read yet);
- in `layered` with RabbitMQ, cold, a second event of a source the
  listener already read and, with `cqrs`, the reaction to an event that
  only fed a projection and the first listener of a project that had
  nothing to consume before and does not publish;
- in `layered` with Kafka and `cqrs`, the first listener of a project that
  had nothing to consume before, in a project that publishes and in one
  that does not; and, in one that publishes, a listener for a second
  source next to the one of a projection;
- with Kafka, an event of another service in a hexagonal module (without
  `cqrs`) and in a vertical-slice module (with it), in listeners written
  together with the add-on `messaging-consumer`; and, cold, two features
  of a vertical-slice module without `cqrs` that read one topic;
- a listener of another module's public event in a hexagonal module.

**Not built yet:** in `hexagonal` without `cqrs`, anything with RabbitMQ;
in `layered`, a listener for a second source with RabbitMQ, a second
event of a source with Kafka, and, without `cqrs`, a listener for a new
source with either and anything else with Kafka (`add-messaging-consumer`
built the first listener there); with RabbitMQ, the first listener of a
project that publishes and had nothing to consume before; in
`vertical-slice` with RabbitMQ, a second feature on a source another
feature already reads; an event from another service in a layered module,
and with RabbitMQ in any module.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

Then read any listener that already exists and the use case the event
will trigger and, for an event from another service, `Destinations`,
`MessagingConfiguration`, `Inbox`, `EventReader`,
`src/main/resources/asyncapi.yaml` and `TestcontainersConfiguration`. A
second listener, or a second event in a listener, follows the first
one's shape exactly.

## 1. Conventions for every base

**Listings.** The listings below leave out the imports of the project's
own classes; add them. Where the project already has a listener, match
its style in what the listings leave open.

**The event is the publisher's.** Its type string, its destination and
its field names are copied from the publisher's contract, never
invented. From the publisher's AsyncAPI document: the destination is
the `address` of the channel, the type string is the `name` of the
message under `components.messages`, and the fields are the
properties of the `data` schema, mapped back to JDK types with the
types listed in [java/messaging.md](java/messaging.md) (`string` with format
`uuid` is `UUID`, and so on). The type string is a constant in the
listener:

```java
static final String ORDER_CANCELLED = "com.acme.orders.order-cancelled.v1";
```

**Payload record.** Named as the publisher names it (`OrderCancelledV1`),
with **only the fields this project reads**, in JDK types. Spring Boot's
`JsonMapper` ignores unknown fields, so the publisher can add fields
without breaking this consumer:

```java
/**
 * The part of {@code order-cancelled.v1} this service reads.
 */
record OrderCancelledV1(@JsonSetter(nulls = Nulls.FAIL) UUID orderId) {
}
```

**A field that is `required` in the contract**, may not be `null` there
and is not a primitive carries `@JsonSetter(nulls = Nulls.FAIL)`, also
inside a nested record and also when the records the project already has
do not carry it: an event without the field, or with `null` in it, is
refused when it is read and ends in the dead letters. Which fields, the
imports and the test of the record are in *A field that the contract
requires* in [java/messaging.md](java/messaging.md).

**A field that is not `required` in the contract**, because older events
do not carry it, **or that may be `null`**, is a wrapper type (`Integer`,
not `int`), and what its absence means is agreed with the user. The
record, the mapping and the test are in *A field that older events do
not carry* in [java/messaging.md](java/messaging.md).

**A list of values that belongs to the publisher** (an `enum` in its
AsyncAPI document) may grow. Read such a field as a `String`, and map
what the reaction needs of it with a `switch` that has a `default`, not
with `valueOf`: a value this project does not know is not an invalid
event, unless the reaction cannot go on without understanding it. What
the `default` gives is part of the mapping agreed with the user. If the
field may be missing, write `case null, default`.

**The time of the event** is `envelope.time()`, not a payload field and
not the current time.

**Each event id once.** The listener records the event in the inbox and
calls the use case in the same transaction. A redelivery finds the inbox
row and is skipped; a failure rolls the row back with the work, so the
retry is processed. The use case must not do anything outside that
transaction. A call to another system does not go there: store that the
work is pending and let a job of `add-scheduled-jobs` make it, with a
key taken from the event, because a crash after the call repeats it.

**The inbox stops an event id, not a fact.** When the publisher announces
the same thing in another event, with another id (it repeated the
operation, or it publishes two versions side by side and the listener
handles both), the reaction runs again. One that sets a state is
harmless. One that creates, adds or subtracts does it twice, unless what
it stores has the key of the fact: the id of the order, never the id of
the event. Write it as the command of `generate-use-case` that creates
unless the thing exists, and turn an amount to add or subtract into such
a thing: a row for each fact (the refund of the order), not a change to a
total. Its test is in section 8. Built with Kafka in `hexagonal` with
`cqrs` and without it, in `layered` without `cqrs` (in a listener that
`add-messaging-consumer` wrote), in `vertical-slice` with `cqrs`, and in a
hexagonal module (without `cqrs`) and a vertical-slice one (with it); with
RabbitMQ, in `hexagonal` with `cqrs`.
In `hexagonal` with `cqrs` and Kafka, also with a listener that handles two
versions of one event that the publisher sends side by side.

**Order is not guaranteed across aggregates** and a redelivery may come
late. If the reaction depends on something that may be missing, or may
already be in the target state, ask the user what should happen: fail
and be retried into the dead letters, or be skipped. To be retried it
must not fail with `IllegalArgumentException`, which is for values that
can never pass.

**A refusal that no retry can change** (the cancellation of an order that
was already delivered) depends on who must know:

- **The publisher.** The refusal is a result, not a failure: the use case
  stores it and publishes it, as *Two results of one operation* in
  `generate-domain-event` says, and raises nothing. It needs the
  `messaging-publisher` add-on. Built with Kafka in `hexagonal` with
  `cqrs` and without it, in `layered` without `cqrs` (in a listener that
  `add-messaging-consumer` wrote), in `vertical-slice` with `cqrs` and in
  a hexagonal module without `cqrs`; with RabbitMQ, in `hexagonal` with
  `cqrs`. With `cqrs` and Kafka, in `hexagonal` and in
  `vertical-slice`, the refusal was also read from its topic.
- **Only a person, who has to act.** The use case raises its exception and
  the dead letters are the right place. With Kafka, an
  `IllegalArgumentException` goes there at once; any other exception of
  the domain is retried first, although no retry can help, and the
  listener waits meanwhile (3 s with the default retries). With RabbitMQ
  both are retried: three attempts, and about 3 s until the dead letter,
  for either (seen in `hexagonal` with `cqrs`, one event of each).

**Skipping is decided by the use case, not by the listener.** When the
existing use case raises an exception for a case the event should skip
(it also serves an endpoint that must answer 404 or 409), give the
reaction its own entry point that treats the case as done: a second
method or use case such as `closeIfOpen`, written and tested as
`generate-use-case` describes, which returns without changing anything.
Show that change as a diff. **Never catch the use case's exception in
the listener**: the use case joined the listener's transaction and has
already marked it for rollback, so the commit fails, the inbox row is
rolled back with it, and the event is retried into the dead letters.

## 2. The subscription (first event from a source)

Skip this section if the project already listens to the source's
destination.

If this is the project's first listener of all, `add-messaging-consumer`
was applied with nothing to consume and left some pieces out. Create the
ones that are missing now; a project that publishes has most of them
(built with Kafka on `hexagonal` and on `layered` with `cqrs`, and with
RabbitMQ on both with `cqrs`, in projects that do not publish; **not
built yet** on another base, or without `cqrs` on `layered` or with
RabbitMQ):

- `Destinations`, a final class with a private constructor, in the
  package that holds `EventEnvelope`;
- the broker's Testcontainers module and its container bean in
  `TestcontainersConfiguration`, from *Containers for the tests* in
  [java/messaging.md](java/messaging.md);
- `org.awaitility:awaitility` with `test` scope (Spring Boot manages its
  version);
- with Kafka, in a project without a bean of the type `ProducerListener`,
  the bean `kafkaProducerListener` and its test, from *The contents of a
  message stay out of the log* in [java/messaging.md](java/messaging.md);
- if `MessagingConfiguration` names `CannotCreateTransactionException`
  (older projects do not: leave this out), in the consuming test, a case
  for a database that cannot be reached: a
  `@MockitoSpyBean TransactionTemplate` whose `executeWithoutResult`
  raises `CannotCreateTransactionException` once more than the attempts
  an event gets (four times by default) and then works; the event is
  handled. The listing is *The test of a database that cannot be
  reached* in section 8.

`<source>` is the aggregate or stream in the destination name: the
Kafka topic `orders.order-events` and the RabbitMQ exchange
`orders.events` both give `order-events` and the prefix `ORDER_EVENTS`
(see *Names* in [java/messaging.md](java/messaging.md)). `<service>` is
this project's `project.name` without a `-service` suffix.

### Kafka

Constants in `Destinations`:

```java
/** Kafka topic of orders-service. */
public static final String ORDER_EVENTS = "orders.order-events";

/** Where this service leaves the order events it could not process. */
public static final String ORDER_EVENTS_DEAD_LETTERS = "orders.order-events.coupons.dlt";
```

The dead-letter topic is `<source topic>.<service>.dlt`, the name the
error handler bean of the add-on builds. Declare it in
`MessagingConfiguration`:

```java
@Bean
NewTopic orderEventsDeadLetters() {
    return TopicBuilder.name(Destinations.ORDER_EVENTS_DEAD_LETTERS).partitions(1).build();
}
```

If `MessagingConfiguration` has no `DefaultErrorHandler` bean, the
add-on was not applied completely: stop and tell the user.

The source topic belongs to the publisher, so nobody creates it in the
tests. Declare it in `TestcontainersConfiguration`, or the listener
starts against a missing topic and the client fills the log with
warnings. If other topics are declared there, name the bean as they are
named:

```java
@Bean
NewTopic orderEventsTopic() {
    return TopicBuilder.name(Destinations.ORDER_EVENTS).partitions(1).build();
}
```

`NewTopic` is `org.apache.kafka.clients.admin.NewTopic` and
`TopicBuilder` is `org.springframework.kafka.config.TopicBuilder`.

### RabbitMQ

Constants in `Destinations`:

```java
/** Exchange of orders-service. */
public static final String ORDER_EVENTS = "orders.events";

/** Queue where this service receives order events. */
public static final String ORDER_EVENTS_QUEUE = "coupons.order-events";

/** Queue of the order events this service could not process. */
public static final String ORDER_EVENTS_DEAD_LETTERS = "coupons.order-events.dlq";

/** Exchange that routes rejected messages to their dead-letter queues. */
public static final String DEAD_LETTER_EXCHANGE = "coupons.dead-letters";
```

The topology, in `MessagingConfiguration`. Keep the dead-letter exchange
if it exists:

```java
@Bean
TopicExchange orderEventsExchange() {
    return new TopicExchange(Destinations.ORDER_EVENTS, true, false);
}

@Bean
Queue orderEventsQueue() {
    return QueueBuilder.durable(Destinations.ORDER_EVENTS_QUEUE)
            .deadLetterExchange(Destinations.DEAD_LETTER_EXCHANGE)
            .deadLetterRoutingKey(Destinations.ORDER_EVENTS_DEAD_LETTERS)
            .build();
}

@Bean
Binding orderEventsBinding(Queue orderEventsQueue, TopicExchange orderEventsExchange) {
    return BindingBuilder.bind(orderEventsQueue).to(orderEventsExchange).with("com.acme.orders.#");
}

@Bean
DirectExchange deadLetterExchange() {
    return new DirectExchange(Destinations.DEAD_LETTER_EXCHANGE, true, false);
}

@Bean
Queue orderEventsDeadLetterQueue() {
    return QueueBuilder.durable(Destinations.ORDER_EVENTS_DEAD_LETTERS).build();
}

@Bean
Binding orderEventsDeadLetterBinding(Queue orderEventsDeadLetterQueue, DirectExchange deadLetterExchange) {
    return BindingBuilder.bind(orderEventsDeadLetterQueue).to(deadLetterExchange)
            .with(Destinations.ORDER_EVENTS_DEAD_LETTERS);
}
```

The types are in `org.springframework.amqp.core`. Declaring the
publisher's exchange too lets this service start before the publisher
ever ran. It must have the type and the durability that the publisher
gives it: with others RabbitMQ refuses the declaration
(`PRECONDITION_FAILED`), and no test shows it, because in the tests this
service creates the exchange. When the contract does not say them, ask.
Bind with the publisher's prefix and `#`, as above, for a listener per
source, and with the exact type for a feature's listener in
`vertical-slice`. Types that share no prefix ending in a dot, and a later
event with another prefix, need a binding each.

**In `vertical-slice` the queue belongs to the feature**, not to the
source: `<service>.<feature>`, with its dead-letter queue
`<service>.<feature>.dlq`, and the constants and beans are named after
the feature. The source exchange keeps the source's name; it and the
dead-letter exchange are declared once, so add only what is missing:

```java
/** RabbitMQ exchange of orders-service. */
public static final String ORDER_EVENTS = "orders.events";

/** Queue of the release-coupon feature, bound to {@link #ORDER_EVENTS}. */
public static final String RELEASE_COUPON_QUEUE = "coupons.release-coupon";

/** Where messages of {@link #RELEASE_COUPON_QUEUE} go when they cannot be processed. */
public static final String RELEASE_COUPON_DEAD_LETTERS = "coupons.release-coupon.dlq";
```

```java
@Bean
TopicExchange orderEventsExchange() {
    return new TopicExchange(Destinations.ORDER_EVENTS, true, false);
}

@Bean
Queue releaseCouponQueue() {
    return QueueBuilder.durable(Destinations.RELEASE_COUPON_QUEUE)
            .deadLetterExchange(Destinations.DEAD_LETTER_EXCHANGE)
            .deadLetterRoutingKey(Destinations.RELEASE_COUPON_DEAD_LETTERS)
            .build();
}

@Bean
Binding releaseCouponBinding(Queue releaseCouponQueue, TopicExchange orderEventsExchange) {
    return BindingBuilder.bind(releaseCouponQueue).to(orderEventsExchange)
            .with("com.acme.orders.order-cancelled.v1");
}

@Bean
Queue releaseCouponDeadLetterQueue() {
    return QueueBuilder.durable(Destinations.RELEASE_COUPON_DEAD_LETTERS).build();
}

@Bean
Binding releaseCouponDeadLetterBinding(Queue releaseCouponDeadLetterQueue, DirectExchange deadLetterExchange) {
    return BindingBuilder.bind(releaseCouponDeadLetterQueue).to(deadLetterExchange)
            .with(Destinations.RELEASE_COUPON_DEAD_LETTERS);
}
```

The binding key is the type the feature handles. A feature therefore
needs this subscription even when another feature already reads the
same source: skip only the exchange.

## 3. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md). The listener, the payload records,
`Inbox` and `EventReader` are in `<inbound adapters>.messaging`.

**One listener per source.** Which of these is it?

- **The project's first listener:** the listing below.
- **A second event of a source it already reads:** *Next to a listener
  that exists*, after the listing. Section 2 adds nothing.
- **An event that until now only feeds a projection:** the listener, its
  `case` and the payload record exist. Add the inbound port and its call,
  as the last point after the listing says, and the fields that the
  record lacks. The events that arrived before have their inbox row, so
  they do not get the reaction. The tests that send this event may need
  what the use case works on to be there first.
- **A second source:** section 2, the listing below, and *Next to a
  listener that exists*.

```java
package <inbound adapters>.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Handles the order events this service reacts to, each event id once.
 */
@Component
class OrderEventsListener {

    static final String CONSUMER = "order-events-listener";
    static final String ORDER_CANCELLED = "com.acme.orders.order-cancelled.v1";

    private static final Logger log = LoggerFactory.getLogger(OrderEventsListener.class);

    private final EventReader reader;
    private final Inbox inbox;
    private final TransactionTemplate transaction;
    private final ReleaseCouponUseCase releaseCoupon;

    OrderEventsListener(EventReader reader, Inbox inbox, TransactionTemplate transaction,
            ReleaseCouponUseCase releaseCoupon) {
        this.reader = reader;
        this.inbox = inbox;
        this.transaction = transaction;
        this.releaseCoupon = releaseCoupon;
    }

    @KafkaListener(topics = Destinations.ORDER_EVENTS, groupId = "${spring.application.name}")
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
                case ORDER_CANCELLED -> {
                    var cancelled = reader.payload(envelope, OrderCancelledV1.class);
                    releaseCoupon.release(new ReleaseCouponCommand(cancelled.orderId()));
                }
                default -> log.debug("Ignoring event type {}", envelope.type());
            }
        });
    }
}
```

With RabbitMQ the listener method receives the raw message instead:

```java
@RabbitListener(queues = Destinations.ORDER_EVENTS_QUEUE)
void on(Message message) {
    handle(new String(message.getBody(), StandardCharsets.UTF_8));
}
```

where `Message` is `org.springframework.amqp.core.Message` and
`RabbitListener` is
`org.springframework.amqp.rabbit.annotation.RabbitListener`.

- `CONSUMER` is the source in kebab case plus `-listener`. It is the
  inbox key: never change it once deployed, or every retained event is
  processed again.
- The listener depends on inbound ports only, never on use case classes.
  With the `cqrs` add-on those are command ports. It maps the payload to
  the port's input, building domain value objects there.
- Reading the envelope happens before the transaction: an unreadable
  message raises `InvalidEventException` and is dead-lettered without
  touching the database.
- The use case bean is transactional and joins the transaction the
  listener opened.
- With the `projections` add-on, an event that also feeds a read model
  calls the projector's port in the same `case`, after the use case.
  Tell the user what sharing the transaction means: when the use case
  refuses the event, the projection does not get it either, and the event
  ends in the dead letters (seen: the refund of an order that was already
  cancelled left its payment as it was).

### Next to a listener that exists

Built with Kafka, in a project with `cqrs` and in one without it, and
with RabbitMQ, in one with `cqrs`, there also cold, with a binding for
each type (41 tests). With Kafka and `cqrs`, a release with
both was also deployed over the one that lacked them, stopped first, with
the same database and consumer group and with events of the second source
waiting in its topic from before.

**A second event of the same source** goes in the listener that exists.
Add to it the type constant, the inbound port as the last constructor
parameter with its field, and one `case`, and create the payload record
next to it. The topic, the consumer group, `CONSUMER` and the dead
letters are the ones it has. With RabbitMQ so are the queue and its
binding, if the binding was made with the publisher's prefix and `#`.
If it was made with the exact type, the new type needs one more `Binding`
bean, named after the event:

```java
@Bean
Binding orderReturnedBinding(Queue orderEventsQueue, TopicExchange orderEventsExchange) {
    return BindingBuilder.bind(orderEventsQueue).to(orderEventsExchange).with("com.acme.orders.order-returned.v1");
}
```

With Kafka, or with a binding that already let this type in, the listener
has been giving an inbox row to its events too, while it ignored them:
those are not handled, not even if they are sent again (seen with Kafka).
With a binding for each type, those events do not reach the queue until
the new binding exists (seen: without it, the test of the new event timed
out), so they should have no inbox row; that was not checked. Tell the
user that the reaction starts with the events that arrive once the last
instance of the previous version has stopped: while both run, the old one
still takes events of this type and leaves them without effect.

**A second source** is a listener of its own, next to the first. With
Kafka:

| What | For the second source |
|---|---|
| `Inbox` and its table, `EventReader`, `InvalidEventException`, the error handler, `kafkaProducerListener`, `application.yaml` | Shared, unchanged |
| `Destinations` | Two more constants: the topic and its dead letters |
| `MessagingConfiguration` | One more `NewTopic` bean, for the dead letters |
| `TestcontainersConfiguration` | One more `NewTopic` bean, for the topic |
| `asyncapi.yaml` | One more channel, with its `receive` operation |
| `<Source>EventsListener`, its payload records with their tests, `<Source>EventsConsumingIntegrationTest` | New |

With RabbitMQ, the rows that differ:

| What | For the second source |
|---|---|
| `Inbox` and its table, `EventReader`, `InvalidEventException`, the recoverer, `application.yaml`, `DEAD_LETTER_EXCHANGE` and its bean | Shared, unchanged |
| `Destinations` | Three more constants: the exchange, the queue and its dead letters |
| `MessagingConfiguration` | Five more beans: the exchange, the queue, its binding, the dead-letter queue and its binding, as section 2 lists them; the key of the queue's binding is the publisher's prefix and `#`, as section 2 says |
| `TestcontainersConfiguration` | Nothing: the service declares the exchange |

`CONSUMER` and, with Kafka, the group id are written as the first listener
writes them. If its `CONSUMER` is `order-events`, without `-listener`, the
second one is `payment-events`; if its group is
`"${spring.application.name}." + CONSUMER`, so is the second one's. With
the plain `"${spring.application.name}"` of the listing, both listeners
share the group, each reading its own topic. Never rename the first
one's to make them match. With Kafka the second source is read from the
oldest event its topic still keeps (`auto-offset-reset: earliest`): tell
the user.

## 4. Base `layered`

The listener, the payload records, `Inbox` and `EventReader` are in
`<base package>.messaging.listener`. The listener is the class of
section 3, with a service in the place of the port:

```java
case ORDER_CANCELLED -> {
    var cancelled = reader.payload(envelope, OrderCancelledV1.class);
    coupons.releaseForOrder(cancelled.orderId());
}
```

With Kafka the listener method is the one of section 3, with one group for
the service; a second source is a listener of its own, as *Next to a
listener that exists* says. It calls one service method per event and
never a repository. The service method's `@Transactional` joins the listener's transaction.
With RabbitMQ the listener method is the `@RabbitListener` one shown at
the end of section 3, which is the same on this base. A second event of
a source the listener already reads is the type constant, the payload
record and the `case`; the queue's binding covers it if it was made with
the publisher's prefix and `#`, and otherwise needs a second `Binding`
bean for the new type.

An event that already feeds a projection has its `case`: call the service
in it, before the projector. When the service refuses the event, the
projection does not get it either, and the event ends in the dead
letters: tell the user. The events that arrived before have their inbox
row, so they do not get the reaction. The tests that send this event may
need what the service works on to be there first (seen: the test of the projection
failed until it created the product).

## 5. Base `vertical-slice`

**One listener per feature**, not one per source: `<Feature>Listener` in
`features.<feature>`, next to the handler that `generate-use-case`
created, with its payload record. `Inbox`, `EventReader` and
`Destinations` are the public classes in `shared.messaging`.

```java
package <base package>.features.releasecoupon;

/**
 * Receives the events that release a coupon and passes them to the handler, each event id once.
 */
@Component
class ReleaseCouponListener {

    static final String CONSUMER = "release-coupon";
    static final String ORDER_CANCELLED = "com.acme.orders.order-cancelled.v1";

    private static final Logger log = LoggerFactory.getLogger(ReleaseCouponListener.class);

    private final EventReader reader;
    private final Inbox inbox;
    private final TransactionTemplate transaction;
    private final ReleaseCouponHandler handler;

    ReleaseCouponListener(EventReader reader, Inbox inbox, TransactionTemplate transaction,
            ReleaseCouponHandler handler) {
        this.reader = reader;
        this.inbox = inbox;
        this.transaction = transaction;
        this.handler = handler;
    }

    @KafkaListener(topics = Destinations.ORDER_EVENTS, groupId = "${spring.application.name}." + CONSUMER)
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
                case ORDER_CANCELLED -> handler.release(reader.payload(envelope, OrderCancelledV1.class).orderId());
                default -> log.debug("Ignoring event type {}", envelope.type());
            }
        });
    }
}
```

with the imports of the listing in section 3.

- `CONSUMER` is the feature name in kebab case. Each feature is a
  consumer of its own, so two features that react to the same event each
  process it once.
- **Kafka:** the group id carries the feature, as above, so every
  feature receives every record. Dead letters of all features share the
  topic of section 2.
- **RabbitMQ:** the feature has its own queue `<service>.<feature>`
  bound to the source exchange and its own dead-letter queue
  `<service>.<feature>.dlq`, declared as section 2 shows for this base.
  The listener method receives the raw message:

  ```java
  @RabbitListener(queues = Destinations.RELEASE_COUPON_QUEUE)
  void on(Message message) {
      handle(new String(message.getBody(), StandardCharsets.UTF_8));
  }
  ```

  with `org.springframework.amqp.core.Message`,
  `org.springframework.amqp.rabbit.annotation.RabbitListener` and
  `java.nio.charset.StandardCharsets` in the place of the
  `KafkaListener` import.
- The handler takes plain values or a record of the feature, never the
  payload record's envelope. Its `@Transactional` method joins the
  listener's transaction.
- With `cqrs` the handler is `<Feature>CommandHandler`.

## 6. Base `modular-monolith`

Built: with Kafka, an event from another service consumed inside a
hexagonal module (without `cqrs`) and inside a vertical-slice module (with
it), each listener written together with the add-on `messaging-consumer`;
and a listener of another module's public event in a hexagonal module.
Then, following this text cold, two features of a vertical-slice module
without `cqrs` that react to one event, on a topic of three partitions:
95 tests, and each feature handled the 30 events sent. With one group for
the module they handled 24 and 6. **Not built yet** with this generator:
an event from another service inside a layered module
(`add-messaging-consumer` built the first listener of one, with Kafka),
and RabbitMQ inside any module.

First settle the origin with the user:

| The event comes from | What to write |
|---|---|
| Another module of this application | A listener of that module's **public event** (below). No add-on, no broker, no inbox |
| Another service | Follow section 3, 4 or 5 for the module's base, with the differences at the end of this section |

### A public event of another module

The event is a record in the other module's package
(`<base package>.orders.OrderCancelled`). If it does not exist, it must
be published first: offer `generate-domain-event` for that module.

Check the direction before writing: module dependencies must not form a
cycle. If the publishing module already calls or listens to this one,
stop and tell the user; `ModularityTest` would fail.

**In a hexagonal module**, the listener is an inbound adapter in
`<inbound adapters>.events` that calls an inbound port:

```java
package <inbound adapters>.events;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to what happens in the orders module.
 */
@Component
class OrderEventsListener {

    private final ReleaseCouponUseCase releaseCoupon;

    OrderEventsListener(ReleaseCouponUseCase releaseCoupon) {
        this.releaseCoupon = releaseCoupon;
    }

    @ApplicationModuleListener
    void on(OrderCancelled event) {
        releaseCoupon.release(new ReleaseCouponCommand(event.orderId()));
    }
}
```

One class per publishing module, one method per event, each named `on`
and told apart by its parameter. A new `<inbound adapters>.events`
package gets a `package-info.java`.

**In a layered module** the method goes in a listener class in
`service`, calling the service; **in a vertical-slice module** it is the
`<Feature>Listener` of the feature, calling its handler.

What `@ApplicationModuleListener` means for the reaction:

- It runs **after** the publisher's transaction committed, in its own
  transaction and on another thread. The publisher does not wait and
  does not see a failure here.
- With the `persistence` add-on, the event publication registry keeps
  the event until this method succeeds, and may deliver it again after a
  restart. The reaction must tolerate a second delivery: make it
  idempotent by what it does (releasing a coupon that is already
  released changes nothing), since there is no inbox here.
- Two deliveries of one event can also run at the same moment, on two
  threads. A reaction that creates something is not safe because its
  use case looks first and saves afterwards: both deliveries find
  nothing, and the second fails on the key with a
  `DataIntegrityViolationException`, or with the use case's own exception
  if it translates it. Read the use case the event will call. If it
  checks and then saves, or raises an exception when the thing exists,
  tell the user before writing the listener and offer to change it to
  the single statement that `generate-use-case` writes for a command
  that creates unless the thing exists, with its test of two calls at
  the same moment.

**Test.** In the base package of the test sources, because the flow
crosses modules: perform the operation in the publishing module through
its API or use case, then wait for the effect in this module:

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderCancellationReleasesCouponIntegrationTest {

    @Test
    void cancellingAnOrderReleasesItsCoupon() {
        // arrange an order that used a coupon, then cancel it through the orders module

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            // assert through this module's API or port that the coupon is free again
        });
    }
}
```

Write both comments out as code. Assert through this module's API when
it has one that shows the effect; otherwise inject the port that reads
it. `await` is
`org.awaitility.Awaitility.await`; add `org.awaitility:awaitility` with
test scope if the project does not have it (Spring Boot manages its
version). Asserting right after the call would race with the listener.
`ModularityTest` must still pass.

### An event from another service, in a module

Follow the section of the module's base with `<base package>.<module>`
in place of `<base package>`, and:

- `Inbox`, `EventReader`, `InvalidEventException`, `Destinations` and
  `MessagingConfiguration` are the shared, public ones in
  `<base package>.shared.messaging`.
- `CONSUMER` is `<module>-<source>-listener`
  (`coupons-order-events-listener`); in a vertical-slice module,
  `<module>-<feature>` (`coupons-release-coupon`).
- Kafka: the group id is `"${spring.application.name}.<module>"`; in a
  vertical-slice module, `"${spring.application.name}." + CONSUMER`: with
  one group for the module, two features that read the same topic would
  share its events, and each would miss some. In a project that already
  has that one group, change the group and never `CONSUMER`: measured
  once, with `auto-offset-reset: earliest` and the previous version
  stopped before the new one started, each new group read the topic from
  the oldest event it still kept, and the inbox skipped what its feature
  had already handled.
- RabbitMQ: the module has its own queue `<service>.<module>.<source>`
  and its own dead-letter queue.

## 7. Contract document

In `src/main/resources/asyncapi.yaml`, following the document that is
there and [java/messaging.md](java/messaging.md):

- the publisher's destination as a channel, if missing, with a
  description that names the consumer group or queue and the
  dead-letter destination;
- the message under `components.messages`, with the publisher's type
  string as its `name` and a `summary` of what this service does with
  it;
- a payload schema with only the fields this service reads, with the
  types of [java/messaging.md](java/messaging.md), and the shared
  `envelope` schema of that file if the document does not have it;
- a reference to the message in the channel and in the `receive`
  operation of that channel. Each channel has its own operation: create
  `receive<Source>Events` with `action: receive` if the channel is new;
- in a document that only described what the service publishes, the
  `info.description` covers both directions, and the `source` of the
  shared `envelope` schema is a plain string, without a `const`. If the
  `subject` of that schema has a `description` that names this service's
  own aggregate ("The order id."), reword it so that it is true of the
  other service's events too ("Id of what the event is about: the order
  id in order events.").

## 8. Tests of an event from another service

One integration test per source, `<Source>EventsConsumingIntegrationTest`,
in the base package of the test sources (the module's test package in a
`modular-monolith`). It sends messages as the publisher would and checks
the effect in the database or through a port. If it exists, add a test
method for the new event.

For Kafka:

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsConsumingIntegrationTest {

    private static final String ORDER_CANCELLED = "com.acme.orders.order-cancelled.v1";

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JdbcClient jdbc;

    @Test
    void handlesAnEventIdOnceEvenWhenItIsDeliveredTwice() {
        var orderId = UUID.randomUUID();
        var repeatedOrderId = UUID.randomUUID();
        // arrange: a coupon redeemed for each of them, saved through its repository or with jdbc
        var eventId = UUID.randomUUID().toString();

        send(orderId, orderCancelled(eventId, orderId));
        // The same id with other data: only the inbox can stop it.
        send(orderId, orderCancelled(eventId, repeatedOrderId));
        var laterOrderId = UUID.randomUUID();
        // arrange one more coupon for laterOrderId
        send(laterOrderId, orderCancelled(UUID.randomUUID().toString(), laterOrderId));

        await().atMost(Duration.ofSeconds(30)).until(() -> couponIsFree(laterOrderId));
        assertThat(couponIsFree(orderId)).isTrue();
        assertThat(couponIsFree(repeatedOrderId)).isFalse();
        assertThat(jdbc.sql("select count(*) from inbox_event where event_id = :id").param("id", eventId)
                .query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void sendsAnUnreadableRecordToTheDeadLetterTopic() {
        try (var consumer = consumers.createConsumer("order-events-dead-letters-test", null)) {
            consumer.subscribe(List.of(Destinations.ORDER_EVENTS_DEAD_LETTERS));
            kafka.send(Destinations.ORDER_EVENTS, "some-key", "not an envelope");

            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                var dead = consumer.poll(Duration.ofMillis(500));
                assertThat(dead).extracting(ConsumerRecord::value).contains("not an envelope");
            });
        }
    }

    private void send(UUID orderId, String body) {
        kafka.send(Destinations.ORDER_EVENTS, orderId.toString(), body);
    }

    private static String orderCancelled(String eventId, UUID orderId) {
        return """
                {"specversion": "1.0", "id": "%s", "source": "/orders-service", "type": "%s",
                 "subject": "%s", "time": "2026-01-10T10:00:00Z", "datacontenttype": "application/json",
                 "data": {"orderId": "%s", "reason": "CUSTOMER_REQUEST", "cancelledAt": "2026-01-10T10:00:00Z"}}
                """.formatted(eventId, ORDER_CANCELLED, orderId, orderId);
    }
}
```

Write the arrange comments and `couponIsFree` out as code.

- **A skipped event** (see section 1) gets a test: send it, then a later
  event, wait for the later one's effect, and assert that the skipped
  event has its inbox row. That shows it was accepted, not retried.
- **An event that must fail** (see section 1) gets a test too, below: the
  unreadable message never reaches the use case.
- **A second event of a source** gets, in the class that exists, its
  "once" test and those of this list that apply to it. **A second
  source** gets a class of its own, with its "once" test and the test of
  the unreadable record.
- When several features of a module read the source, the class stays one:
  it waits for and asserts the effect and the inbox row of each feature, and
  collects the consumer groups of the dead letter over the polls until it
  has the group of each. Built with two features of a vertical-slice module
  without `cqrs`, with Kafka.
- **A reaction that creates, adds or subtracts** (section 1) gets the test
  of the same fact in two events, below.
- **A refusal that is stored and published** (section 1) gets a test:
  send the event, wait for what the use case stored, and assert that the
  event has its inbox row and that `outbox_event` has one row with the
  type of the refusal for that subject.
- **Every new payload record** gets its own test next to it, without a
  broker: an event without a field that the contract requires is refused
  (section 1).
- **A field that older events do not carry** (section 1) gets the test of
  [java/messaging.md](java/messaging.md).
- **A field with a list of values of the publisher** (section 1) gets a
  test that sends a value the contract does not list and checks that the
  reaction happened with what the `default` gives.
- The record key is the one the contract names, `orderId` in the
  listing.
- Each test class uses its own consumer group name for reading dead
  letters (`"<source>-dead-letters-test"`), and the test of an event that
  must fail another one (`"<event>-dead-letters-test"`).
- **"Once" is proven by an id that comes back with other data**, about
  another thing or with another value for the same one. Two equal
  messages prove nothing when the reaction is idempotent by itself.
- **And by ordering.** Send a third event, with another id, and wait for
  its effect: by then the second message has certainly been seen. Only
  then assert the first effect, that the second message had none, and
  the single inbox row. With Kafka the three must reach one partition:
  the topic of the tests has one. If the project declares its test topics
  with more, send the three with one record key, that of the first,
  whatever each is about: the listener does not read the key. With a key
  for each, the later event can overtake the other two, and the test can
  then fail although nothing is wrong: on `layered` without `cqrs`, with
  a topic of three partitions, it failed 20 times of 60, and none of 60
  with one key. With one listener
  per feature or per module there is one inbox row per consumer; add
  `and consumer = '<CONSUMER>'` to the count.
- The sample message is the **publisher's full payload**, with the
  fields this service ignores, so the test also proves they are ignored.
- The dead-letter test of an unreadable message is needed once per
  source, not per event.
- The test of a database that cannot be reached (a `@MockitoSpyBean` of
  `TransactionTemplate`) is needed once per project. If the new listener
  also receives the event of that test, even if it ignores its type, add
  to it, after confirmation, as many failures more as it has for one
  listener (four by default, so eight for two listeners): with fewer, it
  can pass without proving anything.
- `KafkaTemplate` and `ConsumerFactory` are in
  `org.springframework.kafka.core`, `ConsumerRecord` in
  `org.apache.kafka.clients.consumer`, `JdbcClient` in
  `org.springframework.jdbc.core.simple`, and `await` is
  `org.awaitility.Awaitility.await`.

**The test of an event that must fail**, in the same class, when what is
missing makes the reaction fail (section 1). With the helpers of the
Kafka listing:

```java
@Test
void leavesACancellationWithoutACouponInTheDeadLettersAndCanReplayIt() {
    var orderId = UUID.randomUUID();
    var eventId = UUID.randomUUID().toString();
    var body = orderCancelled(eventId, orderId);
    try (var consumer = consumers.createConsumer("order-cancelled-dead-letters-test", null)) {
        consumer.subscribe(List.of(Destinations.ORDER_EVENTS_DEAD_LETTERS));
        send(orderId, body);

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            var dead = consumer.poll(Duration.ofMillis(500));
            assertThat(dead).extracting(ConsumerRecord::value).contains(body);
        });
    }
    // Not accepted: without its inbox row, the same event can be sent again.
    assertThat(inboxRows(eventId)).isZero();

    // arrange: a coupon redeemed for orderId
    send(orderId, body);

    await().atMost(Duration.ofSeconds(30)).until(() -> couponIsFree(orderId));
}

private long inboxRows(String eventId) {
    return jdbc.sql("select count(*) from inbox_event where event_id = :id and consumer = '<CONSUMER>'")
            .param("id", eventId).query(Long.class).single();
}
```

It proves that the event ends in the dead letters without counting as
handled, and that the same message, sent again when what was missing is
there, is handled. It does not prove that the event was retried before:
it also passes with an exception that is not retried.

With RabbitMQ, `send` takes the event type in the place of the id
(`send(ORDER_CANCELLED, body)`), and the wait for the dead letter is the
one of `sendsAnUnreadableMessageToTheDeadLetterQueue`, below, with `body`
as the text it expects.

**The test of the same fact in two events**, in the same class. Here the
reaction stores the refund of the order:

```java
@Test
void refundsAnOrderOnceWhenTwoEventsAnnounceItsCancellation() {
    var orderId = UUID.randomUUID();
    var secondEventId = UUID.randomUUID().toString();

    send(orderId, orderCancelled(UUID.randomUUID().toString(), orderId));
    send(orderId, orderCancelled(secondEventId, orderId));

    // Its inbox row says that the second event was accepted, not left in the dead letters.
    await().atMost(Duration.ofSeconds(30)).until(() -> inboxRows(secondEventId) == 1);
    assertThat(refundsOf(orderId)).isEqualTo(1);
}
```

`inboxRows` is the one above, and `refundsOf` counts the rows of the
order. Without the wait for the second row the test would also pass with a
use case that saves without looking and breaks the `unique`.

**The test of a database that cannot be reached**, in the same class, only
if `MessagingConfiguration` names `CannotCreateTransactionException`
(section 2). With the helpers of the Kafka listing (with RabbitMQ, `send`
takes the event type in the place of the id):

```java
@MockitoSpyBean
TransactionTemplate transaction;

@Test
void waitsForADatabaseThatCannotBeReached() {
    var orderId = UUID.randomUUID();
    // arrange: a coupon redeemed for it
    var unreachable = new CannotCreateTransactionException("No connection");
    // One failure more than the attempts an event gets.
    willThrow(unreachable, unreachable, unreachable, unreachable).willCallRealMethod()
            .given(transaction).executeWithoutResult(any());

    send(orderId, orderCancelled(UUID.randomUUID().toString(), orderId));

    await().atMost(Duration.ofSeconds(30)).until(() -> couponIsFree(orderId));
}
```

`MockitoSpyBean` is in
`org.springframework.test.context.bean.override.mockito`,
`TransactionTemplate` in `org.springframework.transaction.support`,
`CannotCreateTransactionException` in `org.springframework.transaction`,
and `willThrow` and `any` are static methods of
`org.mockito.BDDMockito` and `org.mockito.ArgumentMatchers`.

For RabbitMQ:

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsConsumingIntegrationTest {

    private static final String ORDER_CANCELLED = "com.acme.orders.order-cancelled.v1";

    @Autowired
    RabbitTemplate rabbit;

    @Autowired
    JdbcClient jdbc;

    @Test
    void handlesAnEventIdOnceEvenWhenItIsDeliveredTwice() {
        var orderId = UUID.randomUUID();
        var repeatedOrderId = UUID.randomUUID();
        // arrange: a coupon redeemed for each of them, saved through its repository or with jdbc
        var eventId = UUID.randomUUID().toString();

        send(ORDER_CANCELLED, orderCancelled(eventId, orderId));
        // The same id with other data: only the inbox can stop it.
        send(ORDER_CANCELLED, orderCancelled(eventId, repeatedOrderId));
        var laterOrderId = UUID.randomUUID();
        // arrange one more coupon for laterOrderId
        send(ORDER_CANCELLED, orderCancelled(UUID.randomUUID().toString(), laterOrderId));

        await().atMost(Duration.ofSeconds(30)).until(() -> couponIsFree(laterOrderId));
        assertThat(couponIsFree(orderId)).isTrue();
        assertThat(couponIsFree(repeatedOrderId)).isFalse();
        assertThat(jdbc.sql("select count(*) from inbox_event where event_id = :id").param("id", eventId)
                .query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void sendsAnUnreadableMessageToTheDeadLetterQueue() {
        send(ORDER_CANCELLED, "not an envelope");

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            Message dead = rabbit.receive(Destinations.ORDER_EVENTS_DEAD_LETTERS, 500);
            assertThat(dead).isNotNull();
            assertThat(new String(dead.getBody(), StandardCharsets.UTF_8)).isEqualTo("not an envelope");
        });
    }

    private void send(String routingKey, String body) {
        rabbit.send(Destinations.ORDER_EVENTS, routingKey, MessageBuilder.withBody(body.getBytes(StandardCharsets.UTF_8))
                .setContentType("application/cloudevents+json")
                .build());
    }
}
```

with `orderCancelled` as in the Kafka listing.

- The routing key is the type of the event that is sent; a message with a
  key the queue is not bound with never arrives, the unreadable one
  included.
- `RabbitTemplate` is in `org.springframework.amqp.rabbit.core`,
  `Message` and `MessageBuilder` in `org.springframework.amqp.core`.
- In `vertical-slice` the dead letter is read from the feature's queue
  (`Destinations.RELEASE_COUPON_DEAD_LETTERS`), and a feature with a
  queue of its own gets its dead-letter test even when the source
  already had one for another feature.
- When the existing test has a `send(String body)`, which always uses the
  type of the first event, change it to the one above and pass each event
  its own type: with the type of another event of the same source, the
  test says nothing about the binding of the new one. It passed even
  without that binding; with its own type, it timed out. The event of a
  second source, sent with the type of one of the first, timed out.
- The dead-letter test leaves two `WARN` lines in the build output,
  each followed by a stack trace: `Retries exhausted for message` and
  `Execution of Rabbit message listener failed`. They are how Spring
  AMQP records a dead letter.

## 9. Build

```bash
./mvnw -B verify
```

Expected: the build passes, with the consuming test and
`ArchitectureTest`, and its output has no line containing `WARN` that
was not there before. Two exceptions: with RabbitMQ, the two lines of a
new dead-letter test (section 8) and the three of a test of a database
that cannot be reached; with Kafka, one `ERROR` line for each new dead
letter, if `MessagingConfiguration` logs it, and the one of
`MessagingConfigurationTest` if this change added it.

- Warnings about an unknown topic or partition in a Kafka test: the
  source topic is not declared in `TestcontainersConfiguration`
  (section 2).
- The consuming test times out: check the type constant against the
  sample message character by character, then the destination, then the
  group id or binding.
- An architecture rule about the inbox or the broker fails: the listener
  is in the wrong package, or (in `vertical-slice`) its name does not
  end in `Listener`.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
