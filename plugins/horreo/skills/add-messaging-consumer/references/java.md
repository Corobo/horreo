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
first listener. **Not built yet:** adding the pieces left out with
`generate-event-handler`, and this split with RabbitMQ.

Create: the broker starter, the inbox table, `Inbox`, `EventReader`,
`InvalidEventException`, the envelope, the retry configuration, and an
`asyncapi.yaml` with empty `channels` and `operations` if none exists.

Leave out: the listener, the payload records, `Destinations` (there is
no destination to name yet), the dead-letter destination, the broker's
Testcontainers module, Awaitility, the broker container in
`TestcontainersConfiguration` and the integration test. Nothing would use
them. `generate-event-handler` adds them with the first listener and its
test.

For RabbitMQ, the listener retry settings apply as soon as the first
listener exists. For Kafka, add the error handler bean now and its
dead-letter topic with the first listener.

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
```

For Kafka the source is the topic (`orders.order-events`) and the dead
letters go to the topic `<source topic>.<service>.dlt`, for example
`orders.order-events.shipping.dlt`.

## 4. The inbox and the listener

All in `<consumer package>`.

**`InvalidEventException`**, for messages that can never be processed:

```java
package <consumer package>;

/**
 * A message that is not a valid event envelope or payload. It is dead-lettered at once instead of retried.
 */
class InvalidEventException extends RuntimeException {

    InvalidEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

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
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads envelopes and payloads. Anything unreadable is an {@link InvalidEventException}.
 */
@Component
class EventReader {

    private final JsonMapper json;

    EventReader(JsonMapper json) {
        this.json = json;
    }

    EventEnvelope envelope(String body) {
        try {
            return json.readValue(body, EventEnvelope.class);
        } catch (JacksonException | NullPointerException exception) {
            throw new InvalidEventException("Not a valid event envelope", exception);
        }
    }

    <T> T payload(EventEnvelope envelope, Class<T> type) {
        try {
            return json.treeToValue(envelope.data(), type);
        } catch (JacksonException exception) {
            throw new InvalidEventException("Invalid payload for " + envelope.type(), exception);
        }
    }
}
```

The `NullPointerException` comes from the envelope's own checks when a
required attribute is missing.

**Payload records.** One per consumed event, with only the fields this
service needs, named as in [java/messaging.md](java/messaging.md)
(`OrderPlacedV1`). Unknown fields are ignored by Spring Boot's
`JsonMapper`, so the producer can add fields without breaking the
consumer.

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
 * Handles the order events this service reacts to, each exactly once.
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

`TransactionTemplate` is the bean Spring Boot creates with the
transaction manager of `persistence`. A use case behind a transactional
port joins this transaction. If the work fails, the inbox row is rolled
back with it, so the retry is not mistaken for a duplicate.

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
@Bean
DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka,
        @Value("${messaging.consumer.retries:2}") int retries) {
    var recoverer = new DeadLetterPublishingRecoverer(kafka,
            (record, exception) -> new TopicPartition(record.topic() + ".<service>.dlt", -1));
    var backOff = new ExponentialBackOff(1000, 2);
    backOff.setMaxAttempts(retries);
    var handler = new DefaultErrorHandler(recoverer, backOff);
    handler.addNotRetryableExceptions(InvalidEventException.class);
    return handler;
}

@Bean
NewTopic orderEventsDeadLetters() {
    return TopicBuilder.name(Destinations.ORDER_EVENTS_DEAD_LETTERS).partitions(1).build();
}
```

`DefaultErrorHandler` and `DeadLetterPublishingRecoverer` are in
`org.springframework.kafka.listener`, `TopicPartition` in
`org.apache.kafka.common`, `ExponentialBackOff` in
`org.springframework.util.backoff`. The configuration package may use
the consumer package's `InvalidEventException`: make it public if the
packages differ.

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

The topology, in `MessagingConfiguration` in the configuration package.
The queue sends rejected messages to a dead-letter exchange, which routes
them to the dead-letter queue:

```java
@Bean
TopicExchange orderEventsExchange() {
    return new TopicExchange(Destinations.ORDER_EVENTS, true, false);
}

@Bean
Queue orderEventsQueue() {
    return QueueBuilder.durable(Destinations.ORDER_EVENTS_QUEUE)
            .deadLetterExchange("<service>.dead-letters")
            .deadLetterRoutingKey(Destinations.ORDER_EVENTS_DEAD_LETTERS)
            .build();
}

@Bean
Binding orderEventsBinding(Queue orderEventsQueue, TopicExchange orderEventsExchange) {
    return BindingBuilder.bind(orderEventsQueue).to(orderEventsExchange).with("io.github.corobo.shop.orders.#");
}

@Bean
DirectExchange deadLetterExchange() {
    return new DirectExchange("<service>.dead-letters", true, false);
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
producer's exchange too is harmless (declarations are idempotent) and lets
the service start before the producer has ever run. Bind with the
narrowest routing key that covers the handled types.

Retries are Spring Boot's listener retry. After the last attempt the
message is rejected without requeue, and the queue dead-letters it. An
unreadable message is retried too before it is dead-lettered (a few
seconds with these settings); that is harmless, because reading it fails
before the transaction starts. Add
to `application.yaml`:

```yaml
spring:
  rabbitmq:
    listener:
      simple:
        default-requeue-rejected: false
        retry:
          enabled: true
          max-retries: 2
          initial-interval: 1s
          multiplier: 2
```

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

| Piece | Package |
|---|---|
| `<envelope package>` | `<base package>.messaging` |
| `<consumer package>` | `<base package>.messaging.listener` |
| `MessagingConfiguration` | `<base package>.config` |

A listener calls one service method per event. It never uses
repositories directly.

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

**Not built yet:** RabbitMQ on this base, with its queue per feature.
It was built with Kafka.

| Piece | Package |
|---|---|
| `<envelope package>` | `<base package>.shared.messaging` |
| `Inbox`, `EventReader`, `InvalidEventException` | `<base package>.shared.messaging`, as `public` classes with `public` methods |
| `MessagingConfiguration` | `<base package>.shared.messaging` |
| Listener and payload records | `<base package>.features.<feature>` |

**One listener per feature**, not one per source (see horreo's ADR
0011). `<Feature>Listener` has the shape of the listener in section 4,
with a `case` only for the event types its feature handles (usually
one), and calls `<Feature>Handler` inside the inbox transaction; the handler's `@Transactional` method joins it. Each
feature is a consumer of its own:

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
  `<service>.<feature>.dlq`; declare both in `MessagingConfiguration`
  and add their names to `Destinations`.

Two features that react to the same event each process it once: the
inbox key includes the consumer.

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

**Not built yet.** This section follows the same split as the publisher,
which was built: shared pieces once, the listener inside the module.

This add-on is for events that come from outside the application. A
module that reacts to another module of the same application listens to
its public events instead (see [java/layouts.md](java/layouts.md)); no
broker and no inbox are involved.

**Once for the project:** sections 1 to 3, `InvalidEventException`,
`Inbox` and `EventReader` from section 4, and the broker configuration
of section 5 or 6, with these packages:

| Piece | Package |
|---|---|
| `<envelope package>` | `<base package>.shared.messaging` |
| `Inbox`, `EventReader`, `InvalidEventException` | `<base package>.shared.messaging`, as `public` classes with `public` methods |
| `MessagingConfiguration` | `<base package>.shared.messaging` |

There is one inbox table for all modules.

**For each module that consumes**, follow the section of the module's
base (7, 8 or 9) for the listener and the payload records, with
`<base package>.<module>` in place of `<base package>`. Each module is a
consumer of its own, so that two modules can react to the same event:

- `CONSUMER` starts with the module name (`shipping-order-events`).
- Kafka: the group id is `"${spring.application.name}.<module>"`.
- RabbitMQ: the module has its own queue, `<service>.<module>.<source>`,
  and its own dead-letter queue.

### Architecture rules for `modular-monolith`

In the `ArchitectureTest` of each module that consumes, append the
broker rule of the module's base section. For a hexagonal module, write
the inbox rule against the shared class:

```java
@ArchTest
static final ArchRule the_inbox_is_only_used_by_the_inbound_messaging_adapter =
        noClasses().that().resideOutsideOfPackage(MESSAGING_IN)
                .should().dependOnClassesThat().haveFullyQualifiedName("<base package>.shared.messaging.Inbox")
                .allowEmptyShould(true);
```

## 11. AsyncAPI document

Write or extend `src/main/resources/asyncapi.yaml` as
[java/messaging.md](java/messaging.md) describes, with a `receive`
operation on the producer's channel and one message per handled type.
Payload schemas list only the fields this service reads. Describe the
dead-letter destination in the channel's description.

## 12. Tests

**Unit.** The use cases behind the ports have their own tests with
in-memory fakes. The reader can be tested without Spring: an unreadable
body and a payload of the wrong shape both raise
`InvalidEventException`.

**Integration**, in `src/test/java/<base package path>/`, with the broker
container added to `TestcontainersConfiguration`. It publishes messages to
the broker as the producer would and checks the effect through a port or
the database:

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsConsumingIntegrationTest {

    @Test
    void handlesAnEventOnce() {
        var envelope = …;            // a valid envelope of a handled type
        send(envelope);
        send(envelope);              // redelivery of the same id

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> …);   // the work was done once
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
- Kafka: send with `KafkaTemplate.send(topic, key, body)` and read the
  dead letter with a consumer from `ConsumerFactory`, subscribed to the
  dead-letter topic.
  The source topic belongs to the publisher, so in the tests nobody
  creates it: declare it as a `NewTopic` bean in
  `TestcontainersConfiguration`, or the listener starts against a
  missing topic and the client logs warnings until the first send.

To check "once", count the rows the work created, or the inbox rows for
the event id, after the second message has certainly been processed: send
a third, different event and wait for its effect first.

## 13. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no warnings; the integration test starts
PostgreSQL and the broker, the event is processed once and the unreadable
message ends in the dead-letter destination.

## Without Python

Only the manifest steps use Python; follow [manifest.md](manifest.md) to
validate and record the add-on by hand.
