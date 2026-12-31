# Messaging consumer for Java projects

A listener for Spring Kafka or Spring AMQP that unwraps the shared
envelope, deduplicates with an inbox table in the same transaction as the
work, retries with back-off and dead-letters what cannot be processed.
Read first, from this skill's references:

- [java/messaging.md](java/messaging.md): the envelope, names, broker
  bindings, the AsyncAPI document and the test containers.
- [java/migrations.md](java/migrations.md) and
  [java/versions.md](java/versions.md).

`<base package>` is `project.base-package` and `<base package path>` the
same with `/` instead of `.`. `<consumer package>` and
`<envelope package>` are given per base in sections 7 to 10.
`<service>` is `project.name` without a `-service` suffix, for example
`shipping`.

## Before you start

Run the build and make sure it passes:

```bash
./mvnw -B verify
```

## When there is nothing to consume yet

On a new project, do every step except the source-specific ones.
Built: applying this split with Kafka to a copy of
`java-hexagonal-orders`, cold, and then the saga of `add-saga` as its
first listener; the same split again, cold, with `generate-event-handler`
adding the pieces left out and the first listener; once more, cold, with
a projection of `add-projections` as the first listener; and with Kafka
in two new `vertical-slice` projects, one of them cold, with a projection of
`add-projections` as the first listener. With RabbitMQ, in one new
`vertical-slice` project, cold, also with a projection as the first
listener; before it, only `ArchitectureTest` and `EventReaderTest` were
run, and the application was not started. With Kafka, on `layered` with
`cqrs` too: in a new project that already published (with `rest-api`) and
in one that does not publish, and in each of them, on top of it, the first
listener, once with `generate-event-handler` and once with a projection of
`add-projections`. With RabbitMQ and `cqrs`, on `layered` and on
`hexagonal`, cold, in projects that did not publish, once with a
projection of `add-projections` as the first listener and once with one
of `generate-event-handler`. **Not built yet:** adding the pieces left
out with `generate-event-handler` on `vertical-slice` or, with RabbitMQ,
in a project that publishes; and this split on `layered` without `cqrs`,
and with RabbitMQ on `hexagonal` without it.

Create: the broker starter, the inbox table, `Inbox`, `EventReader`,
`InvalidEventException`, the envelope, the retry configuration, the
Jackson setting of section 4, with Kafka the `spring.properties` of
section 12, an `asyncapi.yaml` with empty `channels` and `operations` if none exists,
and the `EventReaderTest` of section 12, whose payload is a small record
declared in the test.

Leave out: the listener, the payload records, `Destinations` (there is
no destination to name yet), the dead-letter destination, the broker's
Testcontainers module, Awaitility, the broker container in
`TestcontainersConfiguration` and the integration test. Nothing would use
them. In a project that already publishes, `Destinations`, the module, the
container and Awaitility are there: leave them as they are.
`generate-event-handler` adds what is missing with the first listener and
its test; so does `add-projections` on `vertical-slice`, `layered` and
`hexagonal`, when the first listener is the one of a projection.

For RabbitMQ, add the retry settings and the `MessageRecoverer` bean
now; they apply as soon as the first listener exists. For Kafka, add the
error handler bean and the producer listener of section 5 now, the
latter with its test, and the dead-letter topic with the first
listener. The architecture rules of the base section go in now too.

## 1. Dependencies

For Kafka, `spring-boot-starter-kafka`. For RabbitMQ,
`spring-boot-starter-rabbitmq` (Spring AMQP over AMQP 0-9-1; not
`spring-boot-starter-amqp`, which is the AMQP 1.0 client in Spring Boot
4.2):

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-rabbitmq</artifactId>
</dependency>
```

If the `messaging-publisher` add-on already added the starter, do not add
it again. For the tests, the broker's Testcontainers module from
[java/messaging.md](java/messaging.md) and Awaitility:

```xml
<dependency>
  <groupId>org.awaitility</groupId>
  <artifactId>awaitility</artifactId>
  <scope>test</scope>
</dependency>
```

## 2. Inbox table

A new migration, numbered as [java/migrations.md](java/migrations.md)
says:

```sql
create table inbox_event (
    event_id    varchar(255)             not null,
    consumer    varchar(100)             not null,
    type        varchar(255)             not null,
    received_at timestamp with time zone not null,
    primary key (event_id, consumer)
);
```

The key includes the consumer name, so two listeners of the same service
can each process the same event once. The event id is text because
CloudEvents does not require producers to use UUIDs.

The table only grows. Rows older than the broker's retention can no
longer be redelivered and may be deleted; if the user wants that, add a
job with `add-scheduled-jobs`.

## 3. Shared pieces

Create the envelope in `<envelope package>` if it does not exist, as
[java/messaging.md](java/messaging.md) shows. Add to `Destinations` (same
package, create it if needed) the names this service reads from and its
dead-letter destination:

```java
/** RabbitMQ exchange of order events, owned by orders-service. */
public static final String ORDER_EVENTS = "orders.events";

/** Queue of this service bound to {@link #ORDER_EVENTS}. */
public static final String ORDER_EVENTS_QUEUE = "shipping.order-events";

/** Where messages of {@link #ORDER_EVENTS_QUEUE} go when they cannot be processed. */
public static final String ORDER_EVENTS_DEAD_LETTERS = "shipping.order-events.dlq";

/** Exchange that routes rejected messages to their dead-letter queues. */
public static final String DEAD_LETTER_EXCHANGE = "shipping.dead-letters";
```

The queue is `<service>.<source>` and the dead-letter exchange
`<service>.dead-letters`, one for the whole service. In `vertical-slice`
the queue belongs to a feature and is named after it (section 9).

For Kafka the source is the topic (`orders.order-events`) and the dead
letters go to the topic `<source topic>.<service>.dlt`, for example
`orders.order-events.shipping.dlt`. The `<source>` that names the
constants, the listener and the channel is the topic without the
producer's prefix: `order-events` gives `ORDER_EVENTS`,
`ORDER_EVENTS_DEAD_LETTERS`, `OrderEventsListener` and `orderEvents`.

## 4. The inbox and the listener

All in `<consumer package>`.

**`InvalidEventException`**, for messages that can never be processed:

```java
package <consumer package>;

/**
 * A message that is not a valid event envelope or payload. It can never be processed and ends in the dead letters.
 */
class InvalidEventException extends RuntimeException {

    InvalidEventException(String message) {
        super(message);
    }
}
```

It takes no cause: a cause is logged and travels with the dead letter,
and the message of a Jackson exception quotes the value it could not
read.

**`Inbox`**:

```java
package <consumer package>;

import <envelope package>.EventEnvelope;
import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Remembers which events each consumer has processed. Recording an event joins the transaction of the work it
 * triggers, so an event counts as processed if and only if its work is committed.
 */
@Component
class Inbox {

    private final JdbcClient jdbc;

    Inbox(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Records the event for the consumer and says whether this is its first delivery.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    boolean firstDelivery(String consumer, EventEnvelope envelope) {
        return jdbc.sql("""
                insert into inbox_event (event_id, consumer, type, received_at)
                values (:eventId, :consumer, :type, :receivedAt)
                on conflict do nothing
                """)
                .param("eventId", envelope.id())
                .param("consumer", consumer)
                .param("type", envelope.type())
                .param("receivedAt", Timestamp.from(Instant.now()))
                .update() == 1;
    }
}
```

**`EventReader`**, which turns a message body into an envelope or fails
for good:

```java
package <consumer package>;

import <envelope package>.EventEnvelope;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads envelopes and payloads. Anything unreadable is an {@link InvalidEventException}, which says what failed and
 * where, and never quotes the event.
 */
@Component
class EventReader {

    private final JsonMapper json;

    EventReader(JsonMapper json) {
        this.json = json;
    }

    EventEnvelope envelope(String body) {
        EventEnvelope envelope;
        try {
            envelope = json.readValue(body, EventEnvelope.class);
        } catch (JacksonException exception) {
            throw new InvalidEventException("Not a valid event envelope: " + describe(exception));
        }
        if (envelope == null) {
            throw new InvalidEventException("Not a valid event envelope: null");
        }
        return envelope;
    }

    <T> T payload(EventEnvelope envelope, Class<T> type) {
        if (envelope.data().isNull()) {
            throw new InvalidEventException("No payload for " + envelope.type());
        }
        try {
            return json.treeToValue(envelope.data(), type);
        } catch (JacksonException exception) {
            throw new InvalidEventException("Invalid payload for " + envelope.type() + ": " + describe(exception));
        }
    }

    /** The exception, the field and the position; its message and the keys of a map are contents of the event. */
    private static String describe(JacksonException exception) {
        var description = new StringBuilder(exception.getClass().getSimpleName());
        if (!exception.getPath().isEmpty()) {
            description.append(" at ").append(exception.getPath().stream()
                    .map(step -> step.getPropertyName() == null ? "[" + step.getIndex() + "]"
                            : step.from() instanceof Map ? "[key]" : step.getPropertyName())
                    .collect(Collectors.joining(".")));
        }
        var location = exception.getLocation();
        if (location != null && location.getLineNr() > 0) {
            description.append(", line ").append(location.getLineNr()).append(", column ").append(location.getColumnNr());
        }
        return description.toString();
    }
}
```

It gives, for example, `Invalid payload for <type>:
InvalidFormatException at lines.[1].quantity`. Only an envelope has a
position: a payload is read from the tree of the envelope. An envelope
without a required attribute is a `ValueInstantiationException` without
a field, because Jackson wraps the exception of the envelope's own
checks. `"data": null` passes them, because Jackson reads it as a node,
so `payload` refuses it. A body that is just `null` is no error for
Jackson either, so `envelope` refuses it.

A payload without a field that the contract requires is refused here too,
because its record marks the field, as the next paragraph says.

**Payload records.** One per consumed event, with only the fields this
service needs, named as in [java/messaging.md](java/messaging.md)
(`OrderPlacedV1`). A field of an object type that the contract requires,
and that may not be `null` there, carries
`@JsonSetter(nulls = Nulls.FAIL)`, so that an event without it is an
`InvalidEventException` and not a `null` in the use case: which fields,
the listing and the test of the record are in *A field that the contract
requires* in [java/messaging.md](java/messaging.md). A field that the
contract only names ("a payload with `orderId`") is not one of them.
Unknown fields are ignored by Spring Boot's `JsonMapper`, so the producer
can add fields without breaking the consumer. A field whose list of values the producer may extend is a
`String`, not an enum: a value this service does not know is not an
invalid event, unless the work cannot go on without understanding it. A
field that the contract does not require, because older events do not
carry it, or that may be `null`, is a wrapper type with an agreed
meaning for its absence: see *A field that older events do not carry* in
[java/messaging.md](java/messaging.md).

Jackson cuts the decimals of a number to fit an integer: `19.99` in a
`long` field is read as `19`, without an error. Turn that off in
`application.yaml`, unless it is there (`add-rest-api` sets it too):

```yaml
spring:
  jackson:
    deserialization:
      accept-float-as-int: false # 12.99 for an integer is refused, not read as 12
```

Such an event is then an `InvalidEventException` and ends in the dead
letters. So is one with `19.0` or `1e3`: the setting looks at how the
number is written.

**The listener.** One class per source, named after it
(`OrderEventsListener`). It deduplicates and dispatches inside one
transaction, and ignores event types it does not handle:

```java
package <consumer package>;

import <envelope package>.EventEnvelope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Handles the order events this service reacts to, each event id once.
 */
@Component
class OrderEventsListener {

    static final String CONSUMER = "order-events-listener";
    static final String ORDER_PLACED = "io.github.corobo.shop.orders.order-placed.v1";

    private static final Logger log = LoggerFactory.getLogger(OrderEventsListener.class);

    private final EventReader reader;
    private final Inbox inbox;
    private final TransactionTemplate transaction;
    private final PrepareShipmentUseCase prepareShipment;

    OrderEventsListener(EventReader reader, Inbox inbox, TransactionTemplate transaction,
            PrepareShipmentUseCase prepareShipment) {
        this.reader = reader;
        this.inbox = inbox;
        this.transaction = transaction;
        this.prepareShipment = prepareShipment;
    }

    // the broker-specific listener method, see section 5 or 6, calls handle(body)

    void handle(String body) {
        var envelope = reader.envelope(body);
        transaction.executeWithoutResult(status -> {
            if (!inbox.firstDelivery(CONSUMER, envelope)) {
                log.debug("Skipping duplicate event {}", envelope.id());
                return;
            }
            switch (envelope.type()) {
                case ORDER_PLACED -> prepareShipment.prepare(toCommand(reader.payload(envelope, OrderPlacedV1.class)));
                default -> log.debug("Ignoring event type {}", envelope.type());
            }
        });
    }
    …
}
```

`CONSUMER` is the source in kebab case plus `-listener`
(`order-events-listener`), or the feature in `vertical-slice`. It is the
inbox key: never change it once deployed. The `…` stands for private
methods that map a payload to the input of what the listener calls,
such as `toCommand`; a listener that needs none ends after `handle`.

`TransactionTemplate` is the bean Spring Boot creates with the
transaction manager of `persistence`. A use case behind a transactional
port joins this transaction. If the work fails, the inbox row is rolled
back with it, so the retry is not mistaken for a duplicate.

The inbox stops an event id, not a fact. If the producer announces the
same thing in another event, with another id, the work is done again.
Work that sets a state is harmless; work that creates, adds or subtracts
needs the key of the fact (the id of the order, not that of the event) in
what it stores: write it as the command of `generate-use-case` that
creates unless the thing exists, one row for each fact instead of a change
to a total. Its test sends the same fact in two events with different ids,
waits until the second has its inbox row and counts one effect. Built
with Kafka in `hexagonal` with `cqrs` and without it, in `layered`
without `cqrs`, in `vertical-slice` with `cqrs`, and in a hexagonal
module (without `cqrs`) and a vertical-slice one (with it); with
RabbitMQ, in `hexagonal` with `cqrs`.

A use case that calls another system cannot have the inbox row, the call
and its answer in one transaction, and this transaction would hold a
connection while the other system answers. Do not make the call here:
store that the work is pending and let a job of `add-scheduled-jobs`
make it. Give the call a key taken from the event, such as its id, by
which the other system does it only once: a crash or a failure after the
call repeats it.

## 5. Kafka

The listener method:

```java
@KafkaListener(topics = Destinations.ORDER_EVENTS, groupId = "${spring.application.name}")
void on(String body) {
    handle(body);
}
```

Retries and dead letters, in the configuration package, in a class named
`MessagingConfiguration` (create it, or add to it). Spring Boot uses the
`CommonErrorHandler` bean for every listener:

```java
private static final Logger log = LoggerFactory.getLogger(MessagingConfiguration.class);

@Bean
DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka,
        @Value("${messaging.consumer.retries:2}") int retries) {
    var recoverer = new DeadLetterPublishingRecoverer(kafka, (record, exception) -> {
        log.error("Dead letter: {}-{}@{}", record.topic(), record.partition(), record.offset());
        return new TopicPartition(record.topic() + ".<service>.dlt", -1);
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

@Bean
NewTopic orderEventsDeadLetters() {
    return TopicBuilder.name(Destinations.ORDER_EVENTS_DEAD_LETTERS).partitions(1).build();
}
```

`DefaultErrorHandler` and `DeadLetterPublishingRecoverer` are in
`org.springframework.kafka.listener`, `TopicPartition` in
`org.apache.kafka.common`, `ExponentialBackOff` and `FixedBackOff` in
`org.springframework.util.backoff`, `CannotCreateTransactionException`
in `org.springframework.transaction`, `SQLException` in `java.sql`,
`List` in `java.util`. The configuration package may use the consumer
package's `InvalidEventException`: make it public if the packages
differ.

The same class needs the bean `kafkaProducerListener`, with its
`MessagingConfigurationTest`, unless the project has a bean of the type
`ProducerListener`, which the publisher may have left there: the dead
letters are sent with the template of Spring Boot, which logs what
it cannot send. Both are in [java/messaging.md](java/messaging.md) (*The
contents of a message stay out of the log*).

What happens to a record that fails:

- **The database cannot be reached.** The listener opens a transaction
  for every record, so an outage longer than Hikari's
  `connection-timeout` (30 s) shows as
  `CannotCreateTransactionException`. The listener stays on that
  record, and its other partitions wait too, until the database is back.
  Each attempt lasts up to that timeout plus the pause of 1 s; keep the
  sum below Kafka's `max.poll.interval.ms` (5 min), or the consumer
  leaves its group on every attempt.
  A record caught halfway fails first with another exception, and that
  cut spends one of its attempts. With `retries: 0` it was the only one,
  and the record ends in the dead letters. When the database is back
  within the timeout, that is all there is to see: the next attempt waits
  for its connection, opens the transaction and the event is handled.
  When the outage outlasts the timeout, the count starts again after it.
  Seen with Kafka on `vertical-slice`, in one verification, with restarts
  of a second or two and with 20 seconds without the database, and the
  longer outage with 40 and 75 seconds.
- **The disk of the database is full.** The transaction opens and a
  write fails with the SQLSTATE `53100`. The listener waits in the same
  way. If it is the insert into the inbox that fails, the application
  logs only `Record in retry and not yet recovered`, at `INFO`, and the
  cause is in the log of the database; if it is a write with JPA,
  Hibernate also logs two `WARN` lines on each attempt, with the
  SQLSTATE (`HHH000247`) and the message. A record whose own query fills
  the disk waits too. One that already failed twice with an exception of
  the same class does not: a full disk on its last attempt sends it to
  the dead letters.
- **The domain refuses a value** with `IllegalArgumentException` (the
  model's `InvalidValueException` is one), in the mapping, a value
  object or the use case: dead letters, without retries. Only the
  exception itself counts, not its causes: an HTTP client that cannot
  resolve a host name has an `IllegalArgumentException` among them, and
  that call deserves its retries.
- **Anything else**, a bug included: the retries, then the dead letters.
  So is a refusal of the domain that is not an `IllegalArgumentException`
  (the order was already delivered), although no retry can change it. That
  is right when a person has to act. When the producer needs to know, the
  refusal is a result that the use case stores and publishes, without an
  exception: *Two results of one operation* in `generate-domain-event`.

Do not add other errors to `databaseOutage`. The event itself can cause
them, and it would hold the listener for ever: `54000` (a limit of
PostgreSQL) or `53200` (out of memory, also raised for too many locks).
A session cut in the middle of the work on every attempt ends in the
dead letters for the same reason: an event too slow for a time limit of
the database can look exactly like it. It does when the limit cuts the
session while a statement of `JdbcClient` runs, or while the session is
idle. In the flush of Hibernate, and with `statement_timeout`, another
SQLSTATE arrives (seen with Kafka on `vertical-slice`, in one
verification).

A connection pool that is used up and wrong credentials raise
`CannotCreateTransactionException` too, and the events wait for
them as well. With `spring.datasource.connection-fetch: lazy` a
transaction opens without a connection, so an outage raises another
exception and good events end in the dead letters: do not set it here.
A use case with a `REQUIRES_NEW` transaction needs two connections at
once; with a pool that cannot give both, the listener waits forever.

Each dead letter leaves one `ERROR` line with its topic, partition and
offset. While the dead letter itself cannot be sent, the record is tried
again and every attempt leaves more of them. Do not add
the exception or its message, which may quote the event when it is not
an `InvalidEventException`; they travel in the headers of the dead
letter, next to the event itself.

Add to `application.yaml`:

```yaml
spring:
  kafka:
    consumer:
      auto-offset-reset: earliest

messaging:
  consumer:
    retries: 2
```

`earliest` makes a new consumer group start from the oldest retained
event instead of only new ones.

## 6. RabbitMQ

The listener method receives the raw message:

```java
@RabbitListener(queues = Destinations.ORDER_EVENTS_QUEUE)
void on(Message message) {
    handle(new String(message.getBody(), StandardCharsets.UTF_8));
}
```

where `Message` is `org.springframework.amqp.core.Message`.

The topology, in `MessagingConfiguration` in the configuration package
(create it, or add to it: the publisher may have left its exchange bean
there). The queue sends rejected messages to a dead-letter exchange,
which routes them to the dead-letter queue:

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
    return BindingBuilder.bind(orderEventsQueue).to(orderEventsExchange).with("io.github.corobo.shop.orders.#");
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

The types are in `org.springframework.amqp.core`, and `RabbitListener`
is `org.springframework.amqp.rabbit.annotation.RabbitListener`.
Declaring the producer's exchange too lets the service start before the
producer has ever run. It must have the type and the durability that the
producer gives it: with others RabbitMQ refuses the declaration
(`PRECONDITION_FAILED`). Bind with the narrowest routing key that covers
the handled types:
the producer's prefix (its event types up to the event name:
`io.github.corobo.shop.orders.`) and `#` for a listener that handles, or is going
to handle, several types of a source (one listener per source), the
exact type for a listener that handles one (a feature's listener in
`vertical-slice`). A producer may name its types in another format: take
them from its contract, and when they share no prefix that ends in a dot,
declare one binding per type (`#` only stands for whole words between
dots).

Retries are Spring Boot's listener retry. After the last attempt the
message is rejected without requeue, and the queue dead-letters it. An
unreadable message, or one with a value the domain refuses, is retried
too before it is dead-lettered (a few seconds with these settings); that
is harmless, because nothing is committed. When it gives a message up,
Spring AMQP logs two `WARN` lines, each followed by a stack trace:
`Retries exhausted for message` (`RejectAndDontRequeueRecoverer`) and
`Execution of Rabbit message listener failed`
(`ConditionalRejectingErrorHandler`). They are the record of a dead
letter, not a defect.

The trace carries the message of every exception in the chain. An
`InvalidEventException` quotes nothing, but an exception of the domain,
of the database or of a library may: keep the values out of the messages
of the project's own exceptions. The first line also prints the
properties and headers of the message. Of its body it prints the size
only, but a very short one (50 bytes at most) of type `text/plain` or
`application/json` is printed whole. With RabbitMQ, an unreadable event
of the envelope's content type left its size and the
`InvalidEventException`, without a cause under it. The very short body
was checked with those two classes alone, without a broker.

Add to `application.yaml`, under the `spring.rabbitmq` key that may
already be there:

```yaml
spring:
  rabbitmq:
    listener:
      simple:
        default-requeue-rejected: false
        retry:
          enabled: true
          max-retries: 2 # at least 1: with 0, a message goes round without a pause while the disk is full
          initial-interval: 1s
          multiplier: 2
```

An outage of the database would outlast those retries and send good
events to the dead letters. Spring Boot gives a `MessageRecoverer` bean
the messages whose retries are spent; in `MessagingConfiguration`:

```java
@Bean
MessageRecoverer rabbitMessageRecoverer() {
    var requeue = new ImmediateRequeueMessageRecoverer();
    var deadLetter = new RejectAndDontRequeueRecoverer();
    return (message, cause) -> {
        // Back to the queue, until the database is.
        if (databaseOutage(cause)) {
            requeue.recover(message, cause);
        } else {
            deadLetter.recover(message, cause);
        }
    };
}
```

The three recoverers are in `org.springframework.amqp.rabbit.retry`,
`CannotCreateTransactionException` in `org.springframework.transaction`
and `SQLException` in `java.sql`. Add to the class the method
`databaseOutage` of section 5, which says what counts as an outage and
what does not. Only the last attempt of a round counts: a message whose
last attempt was cut halfway ends in the dead letters. While it lasts,
Spring AMQP logs three `WARN` lines for every round of retries, besides
those of Hibernate for each attempt, and the consumer starts again.

## 7. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md).

| Piece | Package |
|---|---|
| `<envelope package>` | `<adapters>.messaging` (see [java/messaging.md](java/messaging.md)) |
| `<consumer package>` | `<inbound adapters>.messaging` |
| Payload records | `<consumer package>` |
| `MessagingConfiguration` | the configuration package |

The listener is an inbound adapter: it depends on inbound ports, never
on use case classes, and maps each payload to the port's input (a command
record with domain types). With the `cqrs` add-on those ports are command
ports. If the work has no port yet, agree it with the user and create the
port and its use case first, with a test that uses in-memory fakes.

### Architecture rules for `hexagonal`

Append to `ArchitectureTest`. Add constants for the messaging packages if
they are missing:

```java
private static final String MESSAGING_IN = "<inbound adapters>.messaging..";
private static final String MESSAGING_OUT = "<outbound adapters>.messaging..";
```

If a rule named `broker_apis_are_only_used_by_the_messaging_adapters`
already exists (the publisher adds the same rule), leave it. Otherwise
append it, and in any case append the inbox rule:

```java
@ArchTest
static final ArchRule broker_apis_are_only_used_by_the_messaging_adapters =
        noClasses().that().resideOutsideOfPackages(MESSAGING_IN, MESSAGING_OUT, CONFIG)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.kafka..", "org.apache.kafka..",
                        "org.springframework.amqp..", "com.rabbitmq..")
                .allowEmptyShould(true);

@ArchTest
static final ArchRule the_inbox_is_only_used_by_the_inbound_messaging_adapter =
        noClasses().that().resideOutsideOfPackages(MESSAGING_IN, CONFIG)
                .should().dependOnClassesThat().resideInAPackage(MESSAGING_IN)
                .allowEmptyShould(true);
```

## 8. Base `layered`

Built with RabbitMQ: a first listener for one source, cold, in a project
that already published with RabbitMQ, calling a service method that
publishes an event of its own. Built with Kafka too: a first listener for
one source, in a project with `cqrs` that does not publish, and in one
without `cqrs` that already published with Kafka. **Not built yet** on
this base: with RabbitMQ, a project that does not publish (with `cqrs`,
`generate-event-handler` wrote the first listener of one). With RabbitMQ
an event whose work fails (a product that does not exist) was dead-lettered and replayed in a project
with `cqrs`, whose listener `add-projections` and
`generate-event-handler` wrote.

| Piece | Package |
|---|---|
| `<envelope package>` | `<base package>.messaging` |
| `<consumer package>` | `<base package>.messaging.listener` |
| Payload records | `<consumer package>` |
| `MessagingConfiguration` | `<base package>.config` |

A listener calls one service method per event. It never uses
repositories directly. It is the listener of section 4 with the service
as its last constructor parameter, in the place of the use case:

```java
case PRICE_UPDATED -> {
    var updated = reader.payload(envelope, PriceUpdatedV1.class);
    products.changePrice(updated.productId(), updated.priceCents());
}
```

The service's `@Transactional` method joins the listener's transaction.
If it also publishes through the outbox, its event is stored in that
same transaction, so a redelivery that the inbox skips publishes
nothing. Each package this skill creates here gets a `package-info.java`:
`messaging.listener`, and `messaging` too when the project does not
publish. When it publishes, `add-messaging-publisher` wrote the one of
`messaging`.

### Architecture rules for `layered`

Append to `ArchitectureTest`, with constants
`MESSAGING = "<base package>.messaging.."` and
`LISTENERS = "<base package>.messaging.listener.."`. If the broker rule
already exists (added by the publisher), leave it:

```java
@ArchTest
static final ArchRule broker_apis_are_only_used_by_messaging =
        noClasses().that().resideOutsideOfPackages(MESSAGING, CONFIG)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.kafka..", "org.apache.kafka..",
                        "org.springframework.amqp..", "com.rabbitmq..")
                .allowEmptyShould(true);

@ArchTest
static final ArchRule listeners_do_not_use_repositories =
        noClasses().that().resideInAPackage(LISTENERS)
                .should().dependOnClassesThat().resideInAPackage(REPOSITORY)
                .allowEmptyShould(true);
```

## 9. Base `vertical-slice`

Built with Kafka, and with RabbitMQ: a first listener on the queue of
its feature, cold, calling a handler that existed, in a project that
already published with RabbitMQ.

| Piece | Package |
|---|---|
| `<envelope package>` | `<base package>.shared.messaging` |
| `Inbox`, `EventReader`, `InvalidEventException` | `<base package>.shared.messaging`, as `public` classes with `public` methods; their constructors stay as listed |
| `MessagingConfiguration` | `<base package>.shared.messaging`, whatever section 5 or 6 says about the configuration package |
| Listener and payload records | `<base package>.features.<feature>` |

**One listener per feature**, not one per source (see horreo's ADR
0011). `<Feature>Listener` has the shape of the listener in section 4,
with a `case` only for the event types its feature handles (usually
one), and calls `<Feature>Handler`, in a field named `handler`, inside
the inbox transaction; the handler's `@Transactional` method joins it.
Each feature is a consumer of its own:

- `CONSUMER` is the feature name in kebab case (`reserve-stock`).
- **Kafka:** its own consumer group, so every feature receives every
  record:

  ```java
  @KafkaListener(topics = Destinations.ORDER_EVENTS, groupId = "${spring.application.name}." + CONSUMER)
  void on(String body) {
      handle(body);
  }
  ```

  Dead letters of all features share the topic
  `<source topic>.<service>.dlt`.
- **RabbitMQ:** its own queue `<service>.<feature>` bound to the
  source exchange, with its own dead-letter queue
  `<service>.<feature>.dlq`. The constants and the beans are named
  after the feature, not after the source:

  ```java
  /** RabbitMQ exchange of order events, owned by orders-service. */
  public static final String ORDER_EVENTS = "orders.events";

  /** Queue of the reserve-stock feature, bound to {@link #ORDER_EVENTS}. */
  public static final String RESERVE_STOCK_QUEUE = "inventory.reserve-stock";

  /** Where messages of {@link #RESERVE_STOCK_QUEUE} go when they cannot be processed. */
  public static final String RESERVE_STOCK_DEAD_LETTERS = "inventory.reserve-stock.dlq";

  /** Exchange that routes rejected messages to their dead-letter queues. */
  public static final String DEAD_LETTER_EXCHANGE = "inventory.dead-letters";
  ```

  ```java
  @RabbitListener(queues = Destinations.RESERVE_STOCK_QUEUE)
  void on(Message message) {
      handle(new String(message.getBody(), StandardCharsets.UTF_8));
  }
  ```

  In `MessagingConfiguration`, the beans of section 6 with these names:
  `orderEventsExchange`, `reserveStockQueue`, `reserveStockBinding`,
  `deadLetterExchange`, `reserveStockDeadLetterQueue` and
  `reserveStockDeadLetterBinding`. The binding key is the type the
  feature handles:

  ```java
  @Bean
  Binding reserveStockBinding(Queue reserveStockQueue, TopicExchange orderEventsExchange) {
      return BindingBuilder.bind(reserveStockQueue).to(orderEventsExchange)
              .with("io.github.corobo.shop.orders.order-placed.v1");
  }
  ```

  The exchange of a source and the dead-letter exchange are declared
  once, whatever the number of features that use them.

Two features that react to the same event each process it once: the
inbox key includes the consumer.

Each package this skill creates here gets a `package-info.java`:
`shared.messaging`, when the project does not publish. When it publishes,
`add-messaging-publisher` wrote the one of `shared.messaging`.

### Architecture rules for `vertical-slice`

Append to `ArchitectureTest`, with a constant
`MESSAGING = "<base package>.shared.messaging.."`. If the broker rule
already exists (the publisher adds the same one), leave it:

```java
@ArchTest
static final ArchRule broker_apis_are_only_used_by_listeners_and_shared_messaging =
        noClasses().that().resideOutsideOfPackage(MESSAGING).and().haveSimpleNameNotEndingWith("Listener")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.kafka..", "org.apache.kafka..",
                        "org.springframework.amqp..", "com.rabbitmq..")
                .allowEmptyShould(true);
```

```java
@ArchTest
static final ArchRule the_inbox_is_only_used_by_listeners =
        noClasses().that().resideOutsideOfPackage(MESSAGING).and().haveSimpleNameNotEndingWith("Listener")
                .should().dependOnClassesThat().haveFullyQualifiedName("<base package>.shared.messaging.Inbox")
                .allowEmptyShould(true);
```

## 10. Base `modular-monolith`

Built with Kafka, in a module whose base is `layered` and in one whose
base is `vertical-slice`: a first listener for one source, cold, in
copies of `java-modular-monolith-shop` (which has no messaging add-on)
to which the two modules had been added. Only in a spike written by
hand: both modules reading the same topic in one project, which is also
the only time the per-module part was applied to a project where the
add-on already was. Then in another copy, which also publishes: a
listener in a module whose base is `hexagonal` (without `cqrs`), and two
in one whose base is `vertical-slice` (with it), each of the three for a
source of its own.
**Not built yet:** RabbitMQ inside a module, and a project with nothing
to consume yet.

This add-on is for events that come from outside the application. A
module that reacts to another module of the same application listens to
its public events instead (see [java/layouts.md](java/layouts.md)); no
broker and no inbox are involved.

The inbox, the reader, the retries and the dead letters belong to the
application and exist once, in `shared`; the listener, its payload
records and its identity as a consumer belong to the module.

**Once for the project:**

1. Sections 1 and 2 as they are. There is one inbox table for all
   modules; it belongs to `shared`, so its name carries no module.
2. Section 3 and, from section 4, `InvalidEventException`, `Inbox` and
   `EventReader`, with these packages:

   | Piece | Package |
   |---|---|
   | `<envelope package>`, `Destinations` | `<base package>.shared.messaging` |
   | `Inbox`, `EventReader`, `InvalidEventException` | `<base package>.shared.messaging`, as `public` classes with `public` methods; their constructors stay as listed |
   | `MessagingConfiguration` | `<base package>.shared.messaging`, whatever section 5 or 6 says about the configuration package |

   The new package gets a `package-info.java` that says what it holds
   (the envelope, the destination names, the inbox and the broker
   configuration that the modules share). `EventReaderTest` (section
   12) goes in the same package of the test sources; it cannot see the
   payload records of a module, so it reads into a record of its own,
   and its payload of the wrong shape has a value of the wrong type (a
   text that is not a UUID).

   With Kafka, for the source `warehouse.shipment-events` in an
   application named `shop`:

   ```java
   package <base package>.shared.messaging;

   /**
    * Topics this application uses, as named in the AsyncAPI document.
    */
   public final class Destinations {

       /** Kafka topic of shipment events, owned by warehouse-service. */
       public static final String SHIPMENT_EVENTS = "warehouse.shipment-events";

       /** Where records of {@link #SHIPMENT_EVENTS} go when this application cannot process them. */
       public static final String SHIPMENT_EVENTS_DEAD_LETTERS = "warehouse.shipment-events.shop.dlt";

       private Destinations() {
       }
   }
   ```

3. The broker configuration of section 5 or 6. `<service>` is the
   application (`project.name` without a `-service` suffix), so with
   Kafka the dead letters of a source go to one topic,
   `<source topic>.<service>.dlt`, whatever the number of modules that
   read the source. `@Bean` method names are global: name the
   dead-letter topic after its source. With Kafka the whole class is:

   ```java
   package <base package>.shared.messaging;

   import java.sql.SQLException;
   import java.util.List;
   import org.apache.kafka.clients.admin.NewTopic;
   import org.apache.kafka.common.TopicPartition;
   import org.slf4j.Logger;
   import org.slf4j.LoggerFactory;
   import org.springframework.beans.factory.annotation.Value;
   import org.springframework.context.annotation.Bean;
   import org.springframework.context.annotation.Configuration;
   import org.springframework.kafka.config.TopicBuilder;
   import org.springframework.kafka.core.KafkaTemplate;
   import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
   import org.springframework.kafka.listener.DefaultErrorHandler;
   import org.springframework.kafka.support.LoggingProducerListener;
   import org.springframework.transaction.CannotCreateTransactionException;
   import org.springframework.util.backoff.ExponentialBackOff;
   import org.springframework.util.backoff.FixedBackOff;

   /**
    * Retries and dead letters of every Kafka listener of this application, whatever its module.
    */
   @Configuration(proxyBeanMethods = false)
   class MessagingConfiguration {

       private static final Logger log = LoggerFactory.getLogger(MessagingConfiguration.class);

       @Bean
       DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka,
               @Value("${messaging.consumer.retries:2}") int retries) {
           var recoverer = new DeadLetterPublishingRecoverer(kafka, (record, exception) -> {
               log.error("Dead letter: {}-{}@{}", record.topic(), record.partition(), record.offset());
               return new TopicPartition(record.topic() + ".shop.dlt", -1);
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

       /** Logs the topic and the error of a record that cannot be sent, without its key and its value. */
       @Bean
       LoggingProducerListener<Object, Object> kafkaProducerListener() {
           var listener = new LoggingProducerListener<Object, Object>();
           listener.setIncludeContents(false);
           return listener;
       }

       @Bean
       NewTopic shipmentEventsDeadLetters() {
           return TopicBuilder.name(Destinations.SHIPMENT_EVENTS_DEAD_LETTERS).partitions(1).build();
       }
   }
   ```

   Its `MessagingConfigurationTest` is the one of
   [java/messaging.md](java/messaging.md) (*The contents of a message
   stay out of the log*).

   The suffix in the recoverer and the constant in `Destinations` must
   give the same topic name. In `application.yaml`, `kafka` goes under
   the `spring` key that is already there and `messaging` is a new
   top-level key. The starter is
   `org.springframework.boot:spring-boot-starter-kafka`, without a
   version.
4. The broker container and, with Kafka, the source topic, in the
   `TestcontainersConfiguration` of the base package of the test
   sources:

   ```java
   @Bean
   @ServiceConnection
   KafkaContainer kafka() {
       return new KafkaContainer("apache/kafka:4.4.0");
   }

   /**
    * The topic belongs to warehouse-service; in the tests nobody else creates it.
    */
   @Bean
   NewTopic shipmentEvents() {
       return TopicBuilder.name(Destinations.SHIPMENT_EVENTS).partitions(1).build();
   }
   ```

   The tag is the default one; use the project's if it has another (*A
   project's own versions* in [java/versions.md](java/versions.md)).

   From now on every `@SpringBootTest` of the project starts the
   listeners; those tests already import that class for the database,
   and get the broker with it: one more container per test context. A
   `@DataJpaTest` imports `DatabaseConfiguration` and starts no broker;
   in a project without that class, it imports this one and starts one
   too.
5. One AsyncAPI document for the application (section 11). The
   description of a channel names the consumer group, or the queue, of
   each module that reads it, and the `summary` of a message says what
   each of those modules does with it.

**For each module that consumes**, follow the section of the module's
base (7, 8 or 9) for the listener and the payload records only, with
`<base package>.<module>` in place of `<base package>`. The table of
packages of that section does not apply: nothing of the list above is
repeated inside the module, and the listener imports the envelope,
`Destinations`, `Inbox` and `EventReader` from
`<base package>.shared.messaging`. Each module is a consumer of its own,
so that two modules can react to the same event:

| Module base | Listener and payload records | `CONSUMER` | Kafka group id |
|---|---|---|---|
| `hexagonal` | `<base package>.<module>.<inbound adapters>.messaging` | `<module>-<source>-listener` | `"${spring.application.name}.<module>"` |
| `layered` | `<base package>.<module>.messaging.listener` | `<module>-<source>-listener` | `"${spring.application.name}.<module>"` |
| `vertical-slice` | `<base package>.<module>.features.<feature>` | `<module>-<feature>` | `"${spring.application.name}." + CONSUMER` |

In a layered module, for the source `warehouse.shipment-events` and the
module `notifications`:

```java
static final String CONSUMER = "notifications-shipment-events-listener";
```

```java
@KafkaListener(topics = Destinations.SHIPMENT_EVENTS, groupId = "${spring.application.name}.notifications")
void on(String body) {
    handle(body);
}
```

In a vertical-slice module, for the feature `awardpoints` of the module
`loyalty`:

```java
static final String CONSUMER = "loyalty-award-points";
```

```java
@KafkaListener(topics = Destinations.SHIPMENT_EVENTS, groupId = "${spring.application.name}." + CONSUMER)
void on(String body) {
    handle(body);
}
```

In a layered module the new packages `messaging` and
`messaging.listener` each get a `package-info.java`; the module's
`messaging` package holds nothing else. A vertical-slice module gets no
`<module>.shared.messaging`.

With RabbitMQ the module would have its own queue,
`<service>.<module>.<source>`, and its own dead-letter queue.

### Architecture rules for `modular-monolith`

In the `ArchitectureTest` of each module that consumes, append the rules
of the module's base section.

- **`layered` module:** the two rules of section 8 as they are, with the
  module's packages in the constants: `MESSAGING` is
  `<base package>.<module>.messaging..`, `LISTENERS`
  `<base package>.<module>.messaging.listener..` and `CONFIG`
  `<base package>.<module>.config..`.
- **`vertical-slice` module:** the two rules of section 9, where
  `MESSAGING` and the name of `Inbox` are the application's, not the
  module's:

  ```java
  private static final String MESSAGING = "<base package>.shared.messaging..";
  ```

  ```java
  @ArchTest
  static final ArchRule broker_apis_are_only_used_by_listeners_and_shared_messaging =
          noClasses().that().resideOutsideOfPackage(MESSAGING).and().haveSimpleNameNotEndingWith("Listener")
                  .should().dependOnClassesThat().resideInAnyPackage(
                          "org.springframework.kafka..", "org.apache.kafka..",
                          "org.springframework.amqp..", "com.rabbitmq..")
                  .allowEmptyShould(true);

  @ArchTest
  static final ArchRule the_inbox_is_only_used_by_listeners =
          noClasses().that().resideOutsideOfPackage(MESSAGING).and().haveSimpleNameNotEndingWith("Listener")
                  .should().dependOnClassesThat().haveFullyQualifiedName("<base package>.shared.messaging.Inbox")
                  .allowEmptyShould(true);
  ```

- **`hexagonal` module**: the broker rule of section 7, and
  the inbox rule against the shared class:

  ```java
  @ArchTest
  static final ArchRule the_inbox_is_only_used_by_the_inbound_messaging_adapter =
          noClasses().that().resideOutsideOfPackage(MESSAGING_IN)
                  .should().dependOnClassesThat().haveFullyQualifiedName("<base package>.shared.messaging.Inbox")
                  .allowEmptyShould(true);
  ```

In a vertical-slice module only the classes of the module are analysed,
so `resideOutsideOfPackage(MESSAGING)` excludes nothing there; it keeps
the rules equal to those of section 9. `ModularityTest` needs no change:
`shared` is an open module.

### The integration test of a module

One `<Source>EventsConsumingIntegrationTest` per module and source, in
the module's package of the test sources
(`src/test/java/<base package path>/<module>/`, not the base package
that section 12 names). In a vertical-slice module too it is named
after the source, and it tests the feature that reads it. It is the
test of section 12 with three differences: it imports
`TestcontainersConfiguration` from the base package, it counts the
inbox rows of the module's own `CONSUMER`, and it recognises the
module's dead letter by the consumer group that gave the record up,
because the dead-letter topic is shared with the other modules. With
Kafka, for the layered module above:

```java
package <base package>.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;

/**
 * Publishes shipment events to Kafka as warehouse-service would and checks what the notifications module does
 * with them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ShipmentEventsConsumingIntegrationTest {

    private static final String SHIPMENT_DISPATCHED = "io.github.corobo.warehouse.shipment-dispatched.v1";
    private static final String CONSUMER = "notifications-shipment-events-listener";
    private static final String GROUP = "shop.notifications";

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
        var eventId = UUID.randomUUID().toString();
        send(orderId, shipmentDispatched(eventId, orderId));
        // The same id with other data: only the inbox can stop it.
        send(orderId, shipmentDispatched(eventId, repeatedOrderId));
        var laterOrderId = UUID.randomUUID();
        send(laterOrderId, shipmentDispatched(UUID.randomUUID().toString(), laterOrderId));

        await().atMost(Duration.ofSeconds(30)).until(() -> notificationsOf(laterOrderId) == 1);
        assertThat(notificationsOf(orderId)).isEqualTo(1);
        assertThat(notificationsOf(repeatedOrderId)).isZero();
        assertThat(jdbc.sql("select count(*) from inbox_event where event_id = :id and consumer = :consumer")
                .param("id", eventId).param("consumer", CONSUMER).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void sendsAnUnreadableRecordToTheDeadLetterTopic() {
        var body = "not an envelope " + UUID.randomUUID();
        try (var consumer = consumers.createConsumer("notifications-dead-letters-test", null)) {
            consumer.subscribe(List.of(Destinations.SHIPMENT_EVENTS_DEAD_LETTERS));
            kafka.send(Destinations.SHIPMENT_EVENTS, "some-key", body);

            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                var dead = consumer.poll(Duration.ofMillis(500));
                assertThat(StreamSupport.stream(dead.spliterator(), false)
                        .filter(record -> body.equals(record.value()))
                        .map(record -> new String(
                                record.headers().lastHeader(KafkaHeaders.DLT_ORIGINAL_CONSUMER_GROUP).value(),
                                StandardCharsets.UTF_8)))
                        .contains(GROUP);
            });
        }
    }

    private void send(UUID orderId, String body) {
        kafka.send(Destinations.SHIPMENT_EVENTS, orderId.toString(), body);
    }

    private long notificationsOf(UUID orderId) {
        return jdbc.sql("select count(*) from notifications_notification where order_id = :id").param("id", orderId)
                .query(Long.class).single();
    }

    private static String shipmentDispatched(String eventId, UUID orderId) {
        return """
                {"specversion": "1.0", "id": "%s", "source": "/warehouse-service", "type": "%s",
                 "subject": "%s", "time": "2026-12-01T10:00:00Z", "datacontenttype": "application/json",
                 "data": {"shipmentId": "%s", "orderId": "%s", "customerId": "%s", "trackingCode": "TRK-1",
                          "dispatchedAt": "2026-12-01T10:00:00Z"}}
                """.formatted(eventId, SHIPMENT_DISPATCHED, orderId, UUID.randomUUID(), orderId, UUID.randomUUID());
    }
}
```

The imports of the project's `TestcontainersConfiguration` and
`Destinations` are left out. `GROUP` is the listener's group id with the
application name written out (`spring.application.name`), and the name
of the test's own consumer group starts with the module. The body of
the unreadable record is different on every run, and the test looks for
it among the dead letters: the topic may hold the records other modules
and earlier tests gave up. In a vertical-slice module `CONSUMER` and
`GROUP` are those of the feature (`loyalty-award-points`,
`shop.loyalty-award-points`). The helpers follow what the module does
with the event: the sample body takes as parameters the fields the
module reads, and the count is of the rows its work writes.

When several features of the module read the source, the class stays one:
it waits for and asserts the effect and the inbox row of each feature, and
collects the consumer groups of the dead letter over the polls until it
has the group of each. Built with two features of a vertical-slice module
without `cqrs`, with Kafka.

The test of the outage (section 12) is written once for the
application, in the first of these classes.

## 11. AsyncAPI document

Write or extend `src/main/resources/asyncapi.yaml` as
[java/messaging.md](java/messaging.md) describes, with a `receive`
operation on the producer's channel and one message per handled type.
Payload schemas list only the fields this service reads. Describe the
dead-letter destination in the channel's description; with RabbitMQ,
also the queue and its binding key. Each message has a `summary` of
what this service does with it. If the document already describes
what the service publishes, reword its `info.description` to cover both
directions.

## 12. Tests

**Unit.** The use cases behind the ports have their own tests with
in-memory fakes. Write `EventReaderTest` next to the reader, without
Spring, with `new EventReader(JsonMapper.builder().build())`: an
envelope and its payload are read, and an unreadable body, an envelope
without `id`, one with `"data": null` and a payload of the wrong shape
each raise `InvalidEventException`. For the third:

```java
@Test
void rejectsANullPayload() {
    var envelope = reader.envelope("""
            {"specversion": "1.0", "id": "1", "source": "/orders-service", "type": "t", "subject": "x",
             "time": "2026-11-25T10:00:00Z", "data": null}
            """);

    assertThatThrownBy(() -> reader.payload(envelope, OrderPlacedV1.class)).isInstanceOf(InvalidEventException.class);
}
```

And one more: the exception names the field and the position, and never
quotes the event:

```java
@Test
void saysWhatItCannotReadWithoutQuotingTheEvent() {
    var envelope = reader.envelope("""
            {"specversion": "1.0", "id": "1", "source": "/orders-service", "type": "t", "subject": "x",
             "time": "2026-11-25T10:00:00Z", "data": {"orderId": "a-secret"}}
            """);

    assertThatThrownBy(() -> reader.payload(envelope, OrderPlacedV1.class)).isInstanceOf(InvalidEventException.class)
            .hasNoCause().hasMessageNotContaining("a-secret").hasMessageContaining("orderId");
    assertThatThrownBy(() -> reader.envelope("a-secret")).isInstanceOf(InvalidEventException.class)
            .hasNoCause().hasMessageNotContaining("a-secret").hasMessageContaining("line 1, column 1");
}
```

A body that is the literal `null` is refused too:

```java
@Test
void rejectsANullBody() {
    assertThatThrownBy(() -> reader.envelope("null")).isInstanceOf(InvalidEventException.class);
}
```

In `saysWhatItCannotReadWithoutQuotingTheEvent`, `orderId` stands for
any field of the payload record that is not a text (`"a-secret"` is a
valid text).

Each payload record gets its own test next to it, `OrderPlacedV1Test`,
from *A field that the contract requires* in
[java/messaging.md](java/messaging.md).

**Integration**, `<Source>EventsConsumingIntegrationTest` (one per
source, in `vertical-slice` too) in `src/test/java/<base package path>/`,
with the broker container added to `TestcontainersConfiguration`. It publishes messages to
the broker as the producer would and checks the effect through a port or
the database:

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsConsumingIntegrationTest {

    @Test
    void handlesAnEventOnce() {
        send(envelope(eventId, orderId));
        send(envelope(eventId, repeatedOrderId));   // the same event id with other data
        send(envelope(laterEventId, laterOrderId));

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> …);   // the work of the later event was done
        // the work of the first event was done, and none for repeatedOrderId
    }

    @Test
    void deadLettersAnUnreadableMessage() {
        send("not an envelope");

        // read it from the dead-letter queue or topic
    }
}
```

- RabbitMQ: send with `RabbitTemplate.send(exchange, routingKey, message)`
  and read the dead letter with `RabbitTemplate.receive(queue, timeout)`.
  The whole test is below.
- Kafka: send with `KafkaTemplate.send(topic, key, body)` and read the
  dead letter with a consumer from `ConsumerFactory`, subscribed to the
  dead-letter topic.
  The source topic belongs to the publisher, so in the tests nobody
  creates it: declare it as a `NewTopic` bean of one partition in
  `TestcontainersConfiguration`, or the listener starts against a
  missing topic and the client logs warnings until the first send.
- Kafka: put `spring.test.context.cache.pause=never` in
  `src/test/resources/spring.properties` (create the file, or add the
  line to it). Without it Spring stops the listeners of a context while
  the tests of another one run. If they were still joining their consumer
  group, they get no partition when they start again until the broker
  gives up the old members, 45 seconds later, and a test that waits 30
  fails, only sometimes. It was seen with three listeners in one group: 6
  of 69 contexts waited between 35 and 45 seconds, and none of 72 with
  the property. The listeners of every context then run until the build
  ends, so each context needs a broker of its own, as
  `TestcontainersConfiguration` gives it. In a project whose test
  contexts share one broker, leave the property out and say so: an idle
  context could take the events of a test.

To check "once", send the event id twice, the second time with other
data, and check that the second has no effect. Two equal messages prove
nothing when the work is idempotent by itself: the effect is the same,
and there is one inbox row, with or without the check of the inbox.
Assert after the second message has certainly been processed: send a
third event, with another id, and wait for its effect first. With Kafka
the three must reach one partition: the topic of the tests has one. In
a project whose test topics have more, send the three with the record key
of the first: with a key for each, the third can overtake the other two
(on `layered` without `cqrs`, with a topic of three partitions, the test
failed 20 times of 60; with one key, none of 60).

**An outage of the database**, once per project, in the first of these
classes, with either broker:

```java
@MockitoSpyBean
TransactionTemplate transaction;

@Test
void waitsForADatabaseThatCannotBeReached() {
    var unreachable = new CannotCreateTransactionException("No connection");
    // One failure more than the attempts an event gets.
    willThrow(unreachable, unreachable, unreachable, unreachable).willCallRealMethod()
            .given(transaction).executeWithoutResult(any());

    send(envelope);              // a valid envelope of a handled type

    await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> …);   // the work was done
}
```

It takes a few seconds and stops no container, but the spy gives the
class a Spring context of its own, with its own broker. The listeners
share the `TransactionTemplate`: if several read this event, add four
failures for each of them. On a project whose `MessagingConfiguration`
predates this behaviour the test fails; offer the change first, as a
diff.
`MockitoSpyBean` is in
`org.springframework.test.context.bean.override.mockito`, `willThrow` in
`org.mockito.BDDMockito` and `any` in `org.mockito.ArgumentMatchers`.

With RabbitMQ:

```java
package <base package>;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Publishes order events to RabbitMQ as orders-service would and checks what the service does with them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsConsumingIntegrationTest {

    private static final String ORDER_PLACED = "io.github.corobo.shop.orders.order-placed.v1";

    @Autowired
    RabbitTemplate rabbit;

    @Autowired
    JdbcClient jdbc;

    @Test
    void handlesAnEventIdOnceEvenWhenItIsDeliveredTwice() {
        var orderId = UUID.randomUUID();
        var repeatedOrderId = UUID.randomUUID();
        var eventId = UUID.randomUUID().toString();

        send(ORDER_PLACED, orderPlaced(eventId, orderId));
        // The same id with other data: only the inbox can stop it.
        send(ORDER_PLACED, orderPlaced(eventId, repeatedOrderId));
        var laterOrderId = UUID.randomUUID();
        send(ORDER_PLACED, orderPlaced(UUID.randomUUID().toString(), laterOrderId));

        await().atMost(Duration.ofSeconds(30)).until(() -> shipmentsOf(laterOrderId) == 1);
        assertThat(shipmentsOf(orderId)).isEqualTo(1);
        assertThat(shipmentsOf(repeatedOrderId)).isZero();
        assertThat(jdbc.sql("select count(*) from inbox_event where event_id = :id").param("id", eventId)
                .query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void sendsAnUnreadableMessageToTheDeadLetterQueue() {
        send(ORDER_PLACED, "not an envelope");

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

    private long shipmentsOf(UUID orderId) {
        return jdbc.sql("select count(*) from shipment where order_id = :id").param("id", orderId)
                .query(Long.class).single();
    }

    private static String orderPlaced(String eventId, UUID orderId) {
        return """
                {"specversion": "1.0", "id": "%s", "source": "/orders-service", "type": "%s",
                 "subject": "%s", "time": "2026-11-25T10:00:00Z", "datacontenttype": "application/json",
                 "data": {"orderId": "%s", "customerId": "%s", "totalCents": 2400}}
                """.formatted(eventId, ORDER_PLACED, orderId, orderId, UUID.randomUUID());
    }
}
```

The import of the project's `Destinations` is left out. The routing key
is the event type, and the sample body is the producer's full payload,
with the fields this service ignores.

- **The effect is read from the database**, with `JdbcClient`, or
  through a port or an endpoint. When the event changes something that
  exists (the price of a product), the second message carries another
  value for the same thing, and the first value must stay.
- **Set up what the event needs** (the product whose price changes) with
  `JdbcClient` or a repository before sending.
- In `vertical-slice` each feature has its inbox rows and its
  dead-letter queue: add `and consumer = '<CONSUMER>'` to the count, and
  read the dead letter from the feature's queue
  (`Destinations.RESERVE_STOCK_DEAD_LETTERS`). The routing key of the
  unreadable message must be one the feature's queue is bound with.
- The dead-letter test takes a few seconds, the time of the retries, and
  leaves in the build output the two `WARN` lines of section 6. The test
  of the outage leaves the three of an outage.

## 13. Build

```bash
./mvnw -B verify
```

Expected: the build passes; the integration test starts PostgreSQL and
the broker, the event is processed once and the unreadable message ends
in the dead-letter destination. With Kafka the output has no warnings
but the two of `KafkaMessageSenderTest`, if the project publishes, one
`ERROR` line (section 5) for each dead letter and the one of
`MessagingConfigurationTest`. With RabbitMQ it
has the `WARN` lines of section 6, two for each dead-letter test and
three for the test of the outage, and no other.

## Without Python

Only the manifest steps use Python; follow [manifest.md](manifest.md) to
validate and record the add-on by hand.
