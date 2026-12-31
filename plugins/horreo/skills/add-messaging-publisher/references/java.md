# Messaging publisher for Java projects

A transactional outbox written with `JdbcClient` in the business
transaction, a relay scheduled with ShedLock, and a sender for Spring
Kafka or Spring AMQP. Read first, from this skill's references:

- [java/messaging.md](java/messaging.md): the envelope, names, broker
  bindings, the AsyncAPI document and the test containers.
- [java/shedlock.md](java/shedlock.md): the lock used by the relay.
- [java/migrations.md](java/migrations.md) and
  [java/versions.md](java/versions.md).

`<base package>` is `project.base-package` and `<base package path>` the
same with `/` instead of `.`. The packages named below (`<outbox
package>`, `<envelope package>`) are given per base in sections 6 to 9.

## Before you start

Run the build and make sure it passes:

```bash
./mvnw -B verify
```

## When there are no events yet

On a new project (for example when `scaffold-project` applies this
add-on), do every step except the event-specific ones: no outbound port,
no adapter, no payload records, no topic or exchange bean and, of
section 11, only the test of the outbox and, with Kafka, the one of its
sender. Create the outbox, the relay and the sender and, if they do not
exist (`add-messaging-consumer` creates them too), the envelope,
`Destinations` with a private constructor only, and an `asyncapi.yaml` with
the `asyncapi`, `info` and `defaultContentType` lines of the example in
[java/messaging.md](java/messaging.md), and empty `channels` and
`operations` (`{}`). The relay then runs and finds nothing to send.
With `observability` applied, section 5 says how to leave those runs out
of the traces. The architecture rules of the base section go in now too:
the sender already uses the broker's API. With RabbitMQ the
`EVENTS` constant and its exchange bean wait for the first event too.
Keep all of step 1, test dependencies included (the broker's
Testcontainers module, Awaitility) and the broker container in
`TestcontainersConfiguration`: `generate-domain-event` adds the first
event later and its integration test expects them. With Kafka create
`MessagingConfiguration` now, with the producer listener of section 5 and
its test as its only content; with RabbitMQ it waits for the exchange
bean.

The state without events, with the limit of the relay and the test of the
Kafka sender, was built on `layered` without `cqrs`, with Kafka, and then
the first event on top of it. Also on `layered` with `cqrs` and
`rest-api`, with Kafka: in one project no event was added afterwards, and
in another, with `auth` and a consumer, the first event was. With
RabbitMQ, on `layered` with `cqrs`, cold, in a project with a consumer,
and then the first event on top of it.

## 1. Dependencies

For Kafka:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-kafka</artifactId>
</dependency>
```

For RabbitMQ:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-rabbitmq</artifactId>
</dependency>
```

This is Spring AMQP over the classic AMQP 0-9-1 protocol, with
`RabbitTemplate`. Do not confuse it with `spring-boot-starter-amqp` and
`spring-boot-starter-amqp-rabbitmq`, which are the AMQP 1.0 clients in
Spring Boot 4.2.

For the tests, the broker's Testcontainers module from
[java/messaging.md](java/messaging.md), and Awaitility (managed by Spring
Boot):

```xml
<dependency>
  <groupId>org.awaitility</groupId>
  <artifactId>awaitility</artifactId>
  <scope>test</scope>
</dependency>
```

## 2. Lock and scheduling

Follow [java/shedlock.md](java/shedlock.md). It is skipped if ShedLock is
already set up, for example by `scheduled-jobs`. Its migration comes
before the one of the outbox, for example `V2__create_shedlock.sql`
and then `V3__create_outbox_event.sql`.

If ShedLock was already set up, set or raise `spring.task.scheduling.pool.size`
in `application.yaml` to the number of `@Scheduled` methods of the
application: the relay adds two.

If `scheduled-jobs` is applied, `ArchitectureTest` has the rule
`scheduling_is_only_used_by_jobs`, and the relay is scheduled without
being a job. Add its package to the ones the rule leaves out, as
`add-scheduled-jobs` writes the rule when this add-on comes first, and
show the diff:

| Base | The rule leaves out |
|---|---|
| `hexagonal` | `SCHEDULING_ADAPTER, MESSAGING_OUT, CONFIG` |
| `layered` | `SCHEDULING, MESSAGING, CONFIG` |
| `vertical-slice` | Nothing changes: the rule has `MESSAGING` from the start |

`MESSAGING_OUT` and `MESSAGING` are the constants of sections 6 and 7.
Built with Kafka, with no events yet, on `layered` with `cqrs` and on
`hexagonal` without it, each with one job: without the change the rule
failed. On `vertical-slice` with `cqrs` and Kafka it passed unchanged, in
a project with the rule and no job.

## 3. Outbox table

A new migration, numbered as [java/migrations.md](java/migrations.md)
says, for example `V3__create_outbox_event.sql`:

```sql
create table outbox_event (
    id           uuid                     primary key,
    position     bigint                   generated always as identity,
    type         varchar(255)             not null,
    subject      varchar(255)             not null,
    destination  varchar(255)             not null,
    payload      text                     not null,
    created_at   timestamp with time zone not null,
    published_at timestamp with time zone
);

create index outbox_event_unpublished_idx on outbox_event (position) where published_at is null;
```

`id` is the envelope's id and `payload` the whole envelope as JSON.
`position` is the order the relay sends in: the database gives it. The
clock would not do, because two instances may disagree on the time and
turn two events of one aggregate around. The number is given at the
insert, not at the commit: two transactions that change the same
aggregate at the same time keep their order only with a lock or a
version on the aggregate.
`destination` is the topic or, with RabbitMQ, the exchange; the relay
uses `type` as the routing key.

## 4. Configuration

Add to `application.yaml` (the `spring` keys below go under the `spring`
key that is already there):

```yaml
outbox:
  relay:
    fixed-delay: PT1S
    batch-size: 100
  retention: P7D
```

For Kafka, also:

```yaml
spring:
  kafka:
    producer:
      acks: all
```

For RabbitMQ, also:

```yaml
spring:
  rabbitmq:
    publisher-confirm-type: simple
```

Connection settings (`spring.kafka.bootstrap-servers`,
`spring.rabbitmq.host`…) are not written here: tests get them from the
container and each environment sets its own.

## 5. The outbox, the relay and the sender

All in `<outbox package>`. The envelope comes from
[java/messaging.md](java/messaging.md) and lives in `<envelope package>`;
create it there if it does not exist.

**`Destinations`**, in `<envelope package>`: the names of the topics or
exchanges this service publishes to, as constants.

```java
package <envelope package>;

/**
 * Topics and exchanges of this service, as named in the AsyncAPI document.
 */
public final class Destinations {

    /** Kafka topic of order events. */
    public static final String ORDER_EVENTS = "orders.order-events";

    private Destinations() {
    }
}
```

With RabbitMQ the service has one exchange for all its events, whatever
the aggregate, and the constant is `EVENTS`:

```java
/** RabbitMQ exchange of the events of this service. */
public static final String EVENTS = "orders.events";
```

**`OutboxMessage`**, what the relay sends:

```java
package <outbox package>;

import java.util.UUID;

/**
 * One row of the outbox: an envelope waiting to be sent to its destination.
 */
record OutboxMessage(UUID id, String type, String subject, String destination, String payload) {
}
```

**`Outbox`**, which appends envelopes in the caller's transaction:

```java
package <outbox package>;

import <envelope package>.EventEnvelope;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Appends events to the outbox table. It must join the transaction that changes the state, so the event is stored
 * if and only if the change is committed.
 */
@Component
public class Outbox {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    Outbox(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String destination, EventEnvelope envelope) {
        jdbc.sql("""
                insert into outbox_event (id, type, subject, destination, payload, created_at)
                values (:id, :type, :subject, :destination, :payload, :createdAt)
                """)
                .param("id", UUID.fromString(envelope.id()))
                .param("type", envelope.type())
                .param("subject", envelope.subject())
                .param("destination", destination)
                .param("payload", json.writeValueAsString(envelope))
                .param("createdAt", Timestamp.from(Instant.now()))
                .update();
    }
}
```

`Propagation.MANDATORY` makes a call outside a transaction fail loudly
instead of storing an event for a change that may be rolled back.

**`MessageSender`**, the port of the relay to the broker:

```java
package <outbox package>;

/**
 * Sends one outbox message to the broker and returns only once the broker has acknowledged it.
 */
interface MessageSender {

    void send(OutboxMessage message) throws Exception;
}
```

**`OutboxRelay`**, which sends pending rows in order and purges old ones:

```java
package <outbox package>;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends pending outbox rows to the broker, oldest first, and deletes the ones published long ago. It stops at the
 * first failure so that events of one aggregate are never sent out of order; the next run retries. It also starts no
 * send late in a run, so that a slow broker does not make it outlast its lock.
 */
@Component
class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    /** A run starts no send after this, half of its lock: the last one has the other half to end. */
    private static final Duration MAX_RUN = Duration.ofSeconds(30);

    private final JdbcClient jdbc;
    private final MessageSender sender;
    private final int batchSize;
    private final Duration retention;

    OutboxRelay(JdbcClient jdbc, MessageSender sender, @Value("${outbox.relay.batch-size:100}") int batchSize,
            @Value("${outbox.retention:P7D}") Duration retention) {
        this.jdbc = jdbc;
        this.sender = sender;
        this.batchSize = batchSize;
        this.retention = retention;
    }

    @Scheduled(fixedDelayString = "${outbox.relay.fixed-delay:PT1S}")
    @SchedulerLock(name = "outbox-relay", lockAtMostFor = "PT1M")
    void relay() {
        relay(MAX_RUN);
    }

    void relay(Duration maxRun) {
        var start = System.nanoTime();
        var pending = jdbc.sql("""
                select id, type, subject, destination, payload from outbox_event
                where published_at is null order by position limit :limit
                """)
                .param("limit", batchSize)
                .query(OutboxMessage.class)
                .list();
        for (var message : pending) {
            if (System.nanoTime() - start >= maxRun.toNanos()) {
                return; // the next run goes on
            }
            try {
                sender.send(message);
            } catch (Exception exception) {
                if (exception instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                log.warn("Could not publish outbox event {} ({}); it will be retried, and the later ones wait for it",
                        message.id(), message.type(), exception);
                return;
            }
            jdbc.sql("update outbox_event set published_at = :now where id = :id")
                    .param("now", Timestamp.from(Instant.now()))
                    .param("id", message.id())
                    .update();
        }
    }

    @Scheduled(fixedDelayString = "${outbox.purge.fixed-delay:PT1H}")
    @SchedulerLock(name = "outbox-purge", lockAtMostFor = "PT10M")
    void purge() {
        jdbc.sql("delete from outbox_event where published_at < :limit")
                .param("limit", Timestamp.from(Instant.now().minus(retention)))
                .update();
    }
}
```

The relay runs outside any transaction: each `update` commits on its own,
so a row is marked as published only after the broker acknowledged it. If
the process stops in between, the row is sent again: that is the
at-least-once guarantee, and why consumers keep an inbox.

A run starts no send after its first 30 seconds, half of its lock, and
the next run goes on. With Kafka a send ends in 20 seconds at most (10
to find the topic, 10 for the acknowledgement), so a run ends before its
lock lapses and two instances do not send at once, while the database
answers. Seen with two instances and a Kafka that took a second for each
answer: no run lasted more than 31 seconds and nothing was sent twice.
With a database that stops answering a run can last longer, but no
instance can take the lock meanwhile: seen with PostgreSQL paused for 75
seconds, where at most the event in flight arrived twice.

Stopping the service waits for the run in progress and then closes the
producer. With a Kafka that did not answer it stopped in about 14
seconds. With a slow one the relay is not interrupted and goes on until
its own limit: it stopped in 22 to 30 seconds. A run that outlasts the 30
seconds that Spring waits (`spring.lifecycle.timeout-per-shutdown-phase`)
is interrupted: it stopped in 32 to 37. The event in flight can arrive
twice; none was lost. That was Kafka and a service without listeners: one
that also had a listener took 39 seconds with a Kafka that did not answer
(one measurement, on `vertical-slice` with `cqrs`).

With RabbitMQ, in a service that also has listeners (`hexagonal` with
`cqrs`, one run of each), it stopped in 29 seconds when the broker took
three for each answer. When the broker did not answer it took 153
seconds, and an instance with nothing to send took 135: stopping a
listener waits for the broker, until the client misses the heartbeats. In
the first two none was lost, and in the second the event in flight arrived
twice.

A send without an acknowledgement in time is repeated by the next run,
and the first one may still arrive: the producer drops what it had not
sent yet, but not what it had already written to the connection. After
Kafka had stopped answering for two and a half minutes, one event
arrived twice. Such a repeat may even arrive after a newer event of its
aggregate, when another instance sent that one: a consumer with an inbox
discards it. Seen with two instances and a request held on its way to
Kafka; with one instance Kafka discarded the late copy.

The limit and its test were built with Kafka on `hexagonal` with `cqrs`
and without it, on `layered` without `cqrs`, on `vertical-slice` with
`cqrs`, and in the shared outbox of a `modular-monolith` with a hexagonal
module that publishes; with RabbitMQ, on `hexagonal` and `vertical-slice`
with `cqrs` and on `layered` without it. The relay's own Kafka producer
and its test were built on the same bases with Kafka. The service was
stopped (`SIGTERM`) with a send in flight on `hexagonal` with `cqrs`, with
either broker, and on `vertical-slice` with `cqrs`, with Kafka.

On `hexagonal` with `cqrs` and Kafka the process was also killed
(`SIGKILL`) in the middle of a run, three times: no instance sent anything
until the lock lapsed, a minute after that run had started; then
everything was sent. The event in flight arrived twice in the two runs
where Kafka had not acknowledged it yet.

**Not built yet:** a stop or a kill with a send in flight anywhere else
(with RabbitMQ no process was killed); and, with RabbitMQ, a run that ends
before its lock when the broker stops answering.

With one instance and a RabbitMQ that took a second for each answer, no
run lasted more than 32 seconds; with one that was paused, a run lasted
139 seconds, until the client missed the heartbeats. Another instance may
then send the same rows too. In one of two runs with two instances it did,
once the lock had lapsed: the event arrived three times, one from each
instance and one from the retry, and the later events once, in order. In
the other run it sent nothing, and the event arrived twice.

The timeouts of the client (`spring.rabbitmq.requested-heartbeat`,
`channel-rpc-timeout`, `connection-timeout`) are not changed here: they
belong to the connection that the listeners of the service use too.

Stopping at the first failure has a cost: an event the broker never
accepts, such as one larger than the limit (1 MB by default in Kafka, in
the producer and in the broker), holds back every later one until
somebody acts. When a payload carries free text or a list, tell the
user and agree on a maximum in the model.

**When an event is stuck.** The `WARN` of every run names the first
pending event, also while the broker cannot be reached: then there is
nothing to do, and the relay goes on when the broker is back. The event
itself is stuck only when the exception under the `WARN` is about that
event (`RecordTooLargeException`) and the broker accepts others. No code
should skip it: the later ones would overtake it, and it would be lost
in silence. What to do with it is the user's decision, one of these:

1. **Make the broker accept it.** Nothing is lost and the order stays.
   For the size in Kafka, raise `max.request.size` of the producer
   (`spring.kafka.producer.properties` in `application.yaml`) and
   `max.message.bytes` of the topic, with `kafka-configs.sh`; raising
   only one is not enough.
2. **Correct its `payload`** in the row, keeping the envelope, its `id`
   and the contract, when the content is what is wrong.
3. **Give it up**, when the consumers can do without it. They never see
   that change, so agree it with them first, and keep a copy of the
   row: the purge deletes it after `outbox.retention`.

   ```sql
   update outbox_event set published_at = now() where id = '<id>';
   ```

The relay goes on by itself in its next run, or after the restart that
the first one needs. Built with Kafka, all three, with an event of
1.2 MB. **Not built yet** with RabbitMQ.

**With `observability` applied**, every run of the relay, once a second,
now leaves a span. Leave them out:
if `ObservabilityConfiguration` has no bean for it, add this one, with
`ScheduledTaskObservationContext` from
`org.springframework.scheduling.support`, and show the diff:

```java
@Bean
ObservationPredicate noOutboxObservations() {
    return (name, context) -> !(context instanceof ScheduledTaskObservationContext task
            && task.getTargetClass().getSimpleName().equals("OutboxRelay"));
}
```

And in `ObservabilityIntegrationTest`, after the `await()` of the traced request,
the line that fails without that bean:

```java
assertThat(spans.getFinishedSpanItems()).noneMatch(span -> span.getName().startsWith("task outboxRelay."));
```

Built on `hexagonal` with `cqrs` and Kafka; without the bean that line
fails.

### Kafka sender

```java
package <outbox package>;

import static java.nio.charset.StandardCharsets.UTF_8;

import <envelope package>.EventEnvelope;
import jakarta.annotation.PreDestroy;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.ProducerListener;
import org.springframework.stereotype.Component;

/**
 * Sends outbox messages to Kafka, keyed by subject so that events of one aggregate stay in order. Its producer is its
 * own: it gives a record up before the relay does, and the rest of the service keeps the timeouts of Kafka.
 */
@Component
class KafkaMessageSender implements MessageSender {

    private static final Map<String, Object> TIMEOUTS = Map.of(
            ProducerConfig.MAX_BLOCK_MS_CONFIG, 10_000,
            ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 8_000,
            ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 9_000);

    private final KafkaTemplate<Object, Object> kafka;

    KafkaMessageSender(ProducerFactory<Object, Object> producers, ProducerListener<Object, Object> listener) {
        this.kafka = new KafkaTemplate<>(producers, TIMEOUTS);
        this.kafka.setProducerListener(listener);
    }

    @Override
    public void send(OutboxMessage message) throws Exception {
        var record = new ProducerRecord<Object, Object>(message.destination(), message.subject(), message.payload());
        record.headers().add("content-type", EventEnvelope.MEDIA_TYPE.getBytes(UTF_8));
        kafka.send(record).get(10, TimeUnit.SECONDS);
    }

    @PreDestroy
    void close() {
        kafka.destroy(); // Spring closes only the producers of its own beans
    }
}
```

The three timeouts go together. `delivery.timeout.ms` (9 seconds) is
below the 10 that the relay waits, so the producer has given the record
up when the relay does; Kafka does not start a producer whose
`delivery.timeout.ms` is below `request.timeout.ms` plus `linger.ms`
(5 ms), hence the 8 seconds; and `max.block.ms`, 60 seconds by default,
is what the first send waits when Kafka does not answer. An
acknowledgement that takes more than 8 seconds counts as a failure.

Kafka advises a `request.timeout.ms` above the `replica.lag.time.max.ms`
of the broker (30 seconds by default). Here it is below: while a replica
that is still registered but has stopped following holds the
acknowledgements back, each run sends the first waiting event again.
Seen once, with three brokers and a longer `broker.session.timeout.ms`
(60 seconds): one event arrived five times, and four with the timeouts
of Kafka, because the relay waits 10 seconds in any case.

They are here and not in `application.yaml` so that the dead letters of
`messaging-consumer` keep the timeouts of Kafka. What is under
`spring.kafka.producer` still applies to this producer, except these
three; a `linger.ms` of more than one second there would stop it from
starting. What is under `spring.kafka.template` does not apply. Its cost
is one more producer in the service: a thread and, with one broker, two
more connections, under a client id without the name of the service
(`producer-1`). The metric `spring.kafka.template` does not count its
sends; `kafka.producer.record.send.total` does, under that client id (seen
on `hexagonal` with `cqrs`).

The topic is declared in the configuration package, in a class named
`MessagingConfiguration` (create it, or add to it):

```java
@Bean
NewTopic orderEventsTopic() {
    return TopicBuilder.name(Destinations.ORDER_EVENTS).partitions(3).build();
}
```

`NewTopic` is `org.apache.kafka.clients.admin.NewTopic` and
`TopicBuilder` is `org.springframework.kafka.config.TopicBuilder`. Spring
Boot creates the topic at startup if it does not exist. In production
topics are often created by the platform instead; then this bean is
harmless.

The same class needs the bean `kafkaProducerListener`, with its
`MessagingConfigurationTest`, unless the project has a bean of the type
`ProducerListener`, which the consumer may have left there: without it,
the log shows the key and the start of the body of an event that cannot
be sent. Both are in [java/messaging.md](java/messaging.md) (*The
contents of a message stay out of the log*).

### RabbitMQ sender

```java
package <outbox package>;

import <envelope package>.EventEnvelope;
import java.nio.charset.StandardCharsets;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Sends outbox messages to a topic exchange, routed by event type, and waits for the broker's confirmation.
 */
@Component
class RabbitMessageSender implements MessageSender {

    private final RabbitTemplate rabbit;

    RabbitMessageSender(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    @Override
    public void send(OutboxMessage message) {
        var amqpMessage = MessageBuilder.withBody(message.payload().getBytes(StandardCharsets.UTF_8))
                .setContentType(EventEnvelope.MEDIA_TYPE)
                .setMessageId(message.id().toString())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        rabbit.invoke(operations -> {
            operations.send(message.destination(), message.type(), amqpMessage);
            operations.waitForConfirmsOrDie(10_000);
            return null;
        });
    }
}
```

The exchange is declared in a class named `MessagingConfiguration`, in
the package the base section gives. Add the bean to it, or create it:

```java
package <configuration package>;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exchanges and queues of this service.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(Destinations.EVENTS, true, false);
    }
}
```

Spring
Boot declares it on the broker when the application connects. Every
publisher component or adapter of the service appends to
`Destinations.EVENTS`, where the listings of the base sections name a
topic constant. A message that reaches the exchange while no queue is
bound to it is dropped by the broker: that is how a topic exchange
works, and the consumers' queues are theirs to declare.

**Event types.** The listings of every base and of the tests write the
default format. With an `event-type` chosen for the project, write the
types as [java/messaging.md](java/messaging.md) says (*Another format for
the event type*), also in `asyncapi.yaml` and the tests.

## 6. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md).

| Piece | Package |
|---|---|
| `<envelope package>` | `<adapters>.messaging` (see [java/messaging.md](java/messaging.md)) |
| `<outbox package>` | `<outbound adapters>.messaging` |
| Event publisher adapter | `<outbound adapters>.messaging` |
| Payload records | `<outbound adapters>.messaging` |
| `MessagingConfiguration` | the configuration package |

**Outbound port.** The application hands events over through a port in
the outbound ports package, in domain types, one per aggregate:

```java
public interface OrderEventPublisher {

    void publish(List<OrderEvent> events);
}
```

If the aggregate records its events (a `pullEvents()` method or similar),
each command handler whose operation records one calls the port right
after saving:

```java
orders.save(order);
events.publish(order.pullEvents());
```

Where the handler creates unless the thing exists, the second line goes
in an `if (orders.saveIfAbsent(order))`: a repeat stores nothing, and
must not announce it.

Add the port to the constructors of those handlers, to their bean methods
in the configuration package, and to their tests with an in-memory fake
that records what was published. Show these changes as one diff. If the
aggregate does not record events, agree with the user where each event is
created, and create it in the domain.

**Adapter.** It maps each domain event to its payload record, wraps it in
an envelope and appends it to the outbox. It runs inside the use case's
transaction, which the configuration package already gives every
command handler.

```java
@Component
class OrderEventsOutboxAdapter implements OrderEventPublisher {

    private static final String SOURCE = "/orders-service";
    private static final String TYPE_PREFIX = "io.github.corobo.shop.orders.";

    private final Outbox outbox;
    private final JsonMapper json;

    OrderEventsOutboxAdapter(Outbox outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void publish(List<OrderEvent> events) {
        for (var event : events) {
            var envelope = switch (event) {
                case OrderPlaced placed -> envelope("order-placed.v1", placed, OrderPlacedV1.from(placed));
                case OrderCancelled cancelled -> envelope("order-cancelled.v1", cancelled, OrderCancelledV1.from(cancelled));
            };
            outbox.append(Destinations.ORDER_EVENTS, envelope);
        }
    }

    private EventEnvelope envelope(String type, OrderEvent event, Object payload) {
        return EventEnvelope.of(SOURCE, TYPE_PREFIX + type, event.orderId().value().toString(), event.occurredAt(),
                json.valueToTree(payload));
    }
}
```

A `switch` over a sealed event type fails to compile when a new event is
added and not mapped. Each payload record has a static `from` method that
copies the fields consumers need.

### Architecture rules for `hexagonal`

Append to `ArchitectureTest`. Add constants for the messaging packages if
they are missing:

```java
private static final String MESSAGING_IN = "<inbound adapters>.messaging..";
private static final String MESSAGING_OUT = "<outbound adapters>.messaging..";
```

If a rule named `broker_apis_are_only_used_by_the_messaging_adapters`
already exists (the consumer adds the same rule), leave it. Otherwise
append:

```java
@ArchTest
static final ArchRule broker_apis_are_only_used_by_the_messaging_adapters =
        noClasses().that().resideOutsideOfPackages(MESSAGING_IN, MESSAGING_OUT, CONFIG)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.kafka..", "org.apache.kafka..",
                        "org.springframework.amqp..", "com.rabbitmq..")
                .allowEmptyShould(true);

@ArchTest
static final ArchRule the_outbox_is_only_used_by_the_outbound_messaging_adapter =
        noClasses().that().resideOutsideOfPackage(MESSAGING_OUT)
                .should().dependOnClassesThat().resideInAPackage(MESSAGING_OUT)
                .allowEmptyShould(true);
```

The second rule allows the configuration package nothing either: it
needs only the `Destinations` constants, which live in the envelope
package.

## 7. Base `layered`

Built with RabbitMQ: the add-on applied before any event existed, cold;
the first event then came from `generate-domain-event`. Then, in a new
project without `cqrs`, the add-on and its first event in one go, which is
what the listings of this section are for.

| Piece | Package |
|---|---|
| `<envelope package>` | `<base package>.messaging` |
| `<outbox package>` | `<base package>.messaging.outbox` |
| Event publishers and payload records | `<base package>.messaging.outbox` |
| `MessagingConfiguration` | `<base package>.config` |

Services publish by calling an event publisher component, one per model
class, from inside their `@Transactional` methods (after an
`insertIfAbsent`, only if it returned `1`: a repeat stores nothing and
must not be announced). It has one public method per event, named as the event without the words of the model
class's name (`priceChanged` for `PriceChanged`, `created` for
`ProductCreated`, `counted` for the `StockCounted` of a `StockItem`),
and each event has a payload record with a factory
that copies from the model object; what the model does not hold, such
as the time, is a parameter:

```java
package <base package>.messaging.outbox;

import java.time.Instant;
import java.util.UUID;

/**
 * Payload of the event {@code PriceChanged}, version 1: the price of a product changed.
 */
record PriceChangedV1(UUID productId, long priceCents, Instant changedAt) {

    static PriceChangedV1 from(Product product, Instant changedAt) {
        return new PriceChangedV1(product.getId(), product.getPriceCents(), changedAt);
    }
}
```

```java
package <base package>.messaging.outbox;

import java.time.Instant;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes what happens to products, through the outbox.
 */
@Component
public class ProductEvents {

    private static final String SOURCE = "/catalog-service";
    private static final String TYPE_PREFIX = "io.github.corobo.shop.catalog.";

    private final Outbox outbox;
    private final JsonMapper json;

    ProductEvents(Outbox outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    public void priceChanged(Product product, Instant now) {
        append("price-changed.v1", product, now, PriceChangedV1.from(product, now));
    }

    private void append(String type, Product product, Instant now, Object payload) {
        outbox.append(Destinations.PRODUCT_EVENTS, EventEnvelope.of(SOURCE, TYPE_PREFIX + type,
                product.getId().toString(), now, json.valueToTree(payload)));
    }
}
```

The imports of the project's own classes are left out. The subject is
the id of the model object as a string, whatever its type. With
RabbitMQ the destination is `Destinations.EVENTS`.

The time of an event is read from a `java.time.Clock` that the service
takes in its constructor, next to the publisher (show the diff):

```java
@Transactional
public Product changePrice(UUID id, long priceCents) {
    var product = get(id);
    product.changePrice(priceCents);
    events.priceChanged(product, clock.instant());
    return product;
}
```

If the project declares no `Clock` bean, add one in the configuration
package (`config` here, `shared.config` in `vertical-slice`):

```java
package <base package>.config;

import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The clock the services read the time from, in microseconds, as PostgreSQL keeps it.
 */
@Configuration(proxyBeanMethods = false)
class ClockConfiguration {

    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }
}
```

The test of a service that publishes is a `@DataJpaTest` that imports
`DatabaseConfiguration`, from the base package of the test sources, the
service and a fixed `Clock`, with the publisher as a `@MockitoBean`
(a `@DataJpaTest` does not load the outbox); it asserts which publisher
method was called, and with what. In a project without
`DatabaseConfiguration` it imports `TestcontainersConfiguration`, like
the other tests of the project. Tests that mock the service itself
are not affected. New packages get a `package-info.java`, as the
packages of the project have.

### Architecture rules for `layered`

Append to `ArchitectureTest`, with a constant
`MESSAGING = "<base package>.messaging.."`:

```java
@ArchTest
static final ArchRule broker_apis_are_only_used_by_messaging =
        noClasses().that().resideOutsideOfPackages(MESSAGING, CONFIG)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.kafka..", "org.apache.kafka..",
                        "org.springframework.amqp..", "com.rabbitmq..")
                .allowEmptyShould(true);
```

If the rule already exists, leave it.

## 8. Base `vertical-slice`

Built with Kafka, and with RabbitMQ: the add-on applied together with
a first event published from a feature that has an endpoint, cold, and
applied before any event existed. Of that second path what is kept is a
reconstruction, the first cold step with its event removed; the spike
written by hand before it left no log. The sender is the same class as
in the other bases.

| Piece | Package |
|---|---|
| `<envelope package>` | `<base package>.shared.messaging` |
| `<outbox package>` | `<base package>.shared.messaging.outbox` |
| `MessagingConfiguration` | `<base package>.shared.messaging` |
| Event publisher and payload records of one feature | `<base package>.features.<feature>` |
| Event publisher and payload records several features use | `<base package>.shared.<concept>` |

The handler of a feature publishes by calling an event publisher
component from inside its `@Transactional` method. The publisher, its
payload record, the `Clock` and the handler's test are the ones shown
for `layered` in the previous section, with the handler in the place of
the service. The publisher and the record start in the feature, with
the class and its event methods package-private, unless events of
several features are written now: then they start in that class's
package in `shared`, with the class and its event methods public. When a
second feature publishes events of the same model class later, they move
there and the class and its event methods become public. Starting in
`shared` was built with Kafka, through `generate-domain-event`, and
together with this add-on in projects with `cqrs`: with Kafka, events of
two features in one go; with RabbitMQ, two events of one model class, from
two features with an endpoint.
With RabbitMQ the destination is `Destinations.EVENTS`.

Handlers are package-private, so the integration test of section 11,
in the base package, goes through the feature's endpoint with
`MockMvcTester` (`@AutoConfigureMockMvc` on the test class) instead of
calling a use case. For a feature that has a handler and no endpoint yet,
the test goes in the feature's package and calls the handler in the place
of the request. Built once, with Kafka and `cqrs`, with the first event
added by `generate-domain-event`; the test passed unchanged once the feature had
its endpoint. New packages get a `package-info.java`, as the
packages of the project have.

`ShedLock`'s `SchedulingConfiguration` goes in
`<base package>.shared.config`.

### Architecture rules for `vertical-slice`

Append to `ArchitectureTest`, with a constant
`MESSAGING = "<base package>.shared.messaging.."`. If the rule already
exists (the consumer adds the same one), leave it:

```java
@ArchTest
static final ArchRule broker_apis_are_only_used_by_listeners_and_shared_messaging =
        noClasses().that().resideOutsideOfPackage(MESSAGING).and().haveSimpleNameNotEndingWith("Listener")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.kafka..", "org.apache.kafka..",
                        "org.springframework.amqp..", "com.rabbitmq..")
                .allowEmptyShould(true);
```

## 9. Base `modular-monolith`

**Not built yet:** RabbitMQ, and modules whose base is not `hexagonal`.
It was built with Kafka, publishing from a hexagonal module.

These add-ons are for events that leave the application. Events between
modules of the same application use the modules' public API instead (see
[java/layouts.md](java/layouts.md)); no broker is involved.

**Once for the project:** sections 1 to 5 and, in section 11, the test of
the outbox and, with Kafka, the one of its sender, with these packages:

| Piece | Package |
|---|---|
| `<envelope package>` | `<base package>.shared.messaging` |
| `<outbox package>` | `<base package>.shared.messaging.outbox` |
| `MessagingConfiguration` | `<base package>.shared.messaging` |
| `SchedulingConfiguration` (ShedLock) | `<base package>.shared.config` |

There is one outbox table, one relay and one sender for all modules.
`Destinations` lists the topics or exchanges of every module.

**For each module that publishes**, follow the section of the module's
base (6, 7 or 8) for the event-specific pieces only: the outbound port,
the adapter or publisher component, and the payload records, with
`<base package>.<module>` in place of `<base package>`. They use the
shared `Outbox`. Event types then carry the module:
`<base package>.<module>.<event-name>.v<major>`, or the project's own
format with the module's package as `{base-package}`.

### Architecture rules for `modular-monolith`

In the `ArchitectureTest` of each module that publishes, append the
broker rule of the module's base section. For a hexagonal module, write
the outbox rule against the shared package:

```java
private static final String OUTBOX = "<base package>.shared.messaging.outbox..";
```

```java
@ArchTest
static final ArchRule the_outbox_is_only_used_by_the_outbound_messaging_adapter =
        noClasses().that().resideOutsideOfPackage(MESSAGING_OUT)
                .should().dependOnClassesThat().resideInAPackage(OUTBOX)
                .allowEmptyShould(true);
```

## 10. AsyncAPI document

Write or extend `src/main/resources/asyncapi.yaml` as
[java/messaging.md](java/messaging.md) describes: the channel for the
destination, one message and one payload schema per event, and a `send`
operation. With RabbitMQ the channel is the service's exchange, as that
file shows.

## 11. Tests

**Mapping.** In `hexagonal`, the command handler tests use the in-memory
fake of the publisher port and assert which domain events were handed
over. In `layered` and `vertical-slice` it is the service or handler
test of section 7.

**The outbox**, once per project, with either broker, in
`<outbox package>` of the test sources. The build would stay green
without it if `append` stopped joining the transaction of its caller, or
if a run of the relay had no end:

```java
package <outbox package>;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * An event is stored if and only if the change that produced it is, and a run of the relay ends in time.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OutboxIntegrationTest {

    @Autowired
    Outbox outbox;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    @Test
    void keepsNoEventOfATransactionThatIsRolledBack() {
        var envelope = EventEnvelope.of("/orders-service", "outbox-test.v1", "some-id", Instant.now(),
                json.createObjectNode());

        transaction.executeWithoutResult(status -> {
            outbox.append("outbox-test", envelope);
            assertThat(rowsOf(envelope)).isEqualTo(1);
            status.setRollbackOnly();
        });

        assertThat(rowsOf(envelope)).isZero();
    }

    @Test
    void startsNoSendOnceTheTimeOfARunHasPassed() {
        var sent = new ArrayList<OutboxMessage>();
        var relay = new OutboxRelay(jdbc, message -> {
            sent.add(message);
            Thread.sleep(1_100);
        }, 100, Duration.ofDays(7));

        transaction.executeWithoutResult(status -> {
            for (var i = 0; i < 3; i++) {
                outbox.append("outbox-test", EventEnvelope.of("/orders-service", "outbox-test.v1", "some-id",
                        Instant.now(), json.createObjectNode()));
            }
            relay.relay(Duration.ofSeconds(1));
            status.setRollbackOnly(); // the relay of the application never sees these rows
        });

        assertThat(sent).hasSize(1);
    }

    private long rowsOf(EventEnvelope envelope) {
        return jdbc.sql("select count(*) from outbox_event where id = :id::uuid").param("id", envelope.id())
                .query(Long.class).single();
    }
}
```

The imports of `TestcontainersConfiguration` and `EventEnvelope` are left
out.

**The Kafka sender**, `KafkaMessageSenderTest`, once per project and only
with Kafka, in `<outbox package>` of the test sources: a Kafka that does
not answer must not hold a run for longer than its lock. It needs no
broker, takes 10 seconds and leaves two `WARN` lines in the build. It
also fails if the sender does not get the producer listener, without
which the log shows the key and the payload of the event. No test fails
if only `delivery.timeout.ms` is removed: an event would then arrive
more times after an outage.

```java
package <outbox package>;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.support.ProducerListener;

/**
 * A Kafka that does not answer does not hold a run of the relay for longer than its lock.
 */
class KafkaMessageSenderTest {

    @Test
    void givesUpInTimeWhenKafkaDoesNotAnswer() throws Exception {
        var failed = new ArrayList<String>();
        var listener = new ProducerListener<Object, Object>() {
            @Override
            public void onError(ProducerRecord<Object, Object> record, RecordMetadata metadata, Exception exception) {
                failed.add(record.topic());
            }
        };
        KafkaMessageSender sender;
        Duration took;
        try (var silent = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) { // accepts and never answers
            sender = new KafkaMessageSender(new DefaultKafkaProducerFactory<>(Map.of(
                    ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "127.0.0.1:" + silent.getLocalPort(),
                    ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                    ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class)), listener);
            var start = System.nanoTime();
            assertThatThrownBy(() -> sender.send(
                    new OutboxMessage(UUID.randomUUID(), "sender-test.v1", "some-id", "some-topic", "{}")))
                    .hasStackTraceContaining("TimeoutException");
            took = Duration.ofNanos(System.nanoTime() - start);
        }
        sender.close();

        assertThat(took).isLessThan(Duration.ofSeconds(20));
        assertThat(failed).containsExactly("some-topic"); // the listener of the service, which logs no contents
    }
}
```

**Integration**, `<Aggregate>EventsPublishingIntegrationTest` in
`src/test/java/<base package path>/`, through the whole path: change
state through an inbound port, a service or (in `vertical-slice`) an
endpoint, then read the message from the broker. For a feature without
an endpoint, section 8 says where the test goes and what it calls. Add
the broker container to `TestcontainersConfiguration` first.

For Kafka:

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsPublishingIntegrationTest {

    @Autowired
    PlaceOrderUseCase placeOrder;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JsonMapper json;

    @Test
    void publishesAnOrderPlacedEventThroughTheOutbox() {
        try (var consumer = consumers.createConsumer("publishing-test", null, null, fromTheStart())) {
            consumer.subscribe(List.of(Destinations.ORDER_EVENTS));
            var id = placeOrder.place(…);

            var received = new ArrayList<ConsumerRecord<String, String>>();
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                consumer.poll(Duration.ofMillis(500)).forEach(received::add);
                assertThat(received).anySatisfy(record -> {
                    assertThat(record.key()).isEqualTo(id.value().toString());
                    var envelope = json.readValue(record.value(), EventEnvelope.class);
                    assertThat(envelope.type()).isEqualTo("io.github.corobo.shop.orders.order-placed.v1");
                });
            });
        }
    }

    private static Properties fromTheStart() {
        var properties = new Properties();
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return properties;
    }
}
```

The consumer reads from the start of the topic, set on the consumer
itself: a property on `@SpringBootTest` would start one more application
context, with its own broker. Do not create
`src/test/resources/application.yaml` for it either: a file with that
name replaces the main one in the tests instead of adding to it.

`ConsumerFactory` is `org.springframework.kafka.core.ConsumerFactory`,
`ConsumerConfig` is `org.apache.kafka.clients.consumer.ConsumerConfig`,
`Properties` is `java.util.Properties` and `await` is
`org.awaitility.Awaitility.await`.

For RabbitMQ, the test binds a queue of its own to the exchange, changes
state and reads the message from that queue:

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsPublishingIntegrationTest {

    private static final String QUEUE = "order-events-publishing-test";

    @Autowired
    PlaceOrderUseCase placeOrder;

    @Autowired
    AmqpAdmin amqp;

    @Autowired
    RabbitTemplate rabbit;

    @Autowired
    JsonMapper json;

    @BeforeEach
    void bindAQueueToTheExchange() {
        amqp.declareQueue(new Queue(QUEUE));
        amqp.declareBinding(new Binding(QUEUE, Binding.DestinationType.QUEUE, Destinations.EVENTS, "#", null));
    }

    @Test
    void publishesAnOrderPlacedEventThroughTheOutbox() {
        var id = placeOrder.place(…);
        var key = id.value().toString();

        var received = new ArrayList<Message>();
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            for (var message = rabbit.receive(QUEUE, 500); message != null; message = rabbit.receive(QUEUE, 500)) {
                if (envelope(message).subject().equals(key)) {
                    received.add(message);
                }
            }
            assertThat(received).extracting(message -> message.getMessageProperties().getReceivedRoutingKey())
                    .containsExactly("io.github.corobo.shop.orders.order-placed.v1");
        });

        var message = received.getFirst();
        var placed = envelope(message);
        assertThat(message.getMessageProperties().getContentType()).isEqualTo(EventEnvelope.MEDIA_TYPE);
        assertThat(message.getMessageProperties().getMessageId()).isEqualTo(placed.id());
        assertThat(placed.source()).isEqualTo("/orders-service");
        assertThat(placed.type()).isEqualTo("io.github.corobo.shop.orders.order-placed.v1");
    }

    private EventEnvelope envelope(Message message) {
        return json.readValue(new String(message.getBody(), StandardCharsets.UTF_8), EventEnvelope.class);
    }
}
```

- The queue is bound **before** the change: the broker drops what
  reaches an exchange with no queue bound.
- `new Queue(name)` is durable, not exclusive and not auto-delete:
  RabbitMQ 4 refuses transient non-exclusive queues, and an auto-delete
  queue disappears after the first `receive`. It outlives the test, and
  every test that shares the application context publishes to the same
  exchange, so the test keeps only the messages whose `subject` is the
  id it created. Declaring a queue and a binding that already exist does
  nothing.
- `rabbit.receive(queue, 500)` waits up to half a second and returns
  `null` when the queue is empty.
- `AmqpAdmin`, `Binding`, `Message` and `Queue` are in
  `org.springframework.amqp.core`, `RabbitTemplate` in
  `org.springframework.amqp.rabbit.core`.
- This test ran on `hexagonal` with a use case, and on `layered` and
  `vertical-slice` with a service and an endpoint in its place.

## 12. Build

```bash
./mvnw -B verify
```

Expected: the build passes; the integration test starts PostgreSQL and
the broker, and the event arrives in its envelope. With RabbitMQ this
add-on adds no warnings (the tests of a listener have their own). With
Kafka the only ones it adds are the two `WARN` lines of
`KafkaMessageSenderTest`, and it adds one `ERROR` line with a stack
trace, the one of `MessagingConfigurationTest`.

## Without Python

Only the manifest steps use Python; follow [manifest.md](manifest.md) to
validate and record the add-on by hand.
