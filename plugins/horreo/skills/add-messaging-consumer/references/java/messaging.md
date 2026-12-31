<!-- synced from shared/references/java/messaging.md; do not edit -->
# Messaging in Java projects

What every messaging add-on shares: the event envelope, how events are
named and routed on each broker, the AsyncAPI document and the test
containers. The publisher, the consumer and the projections each add their
own pieces on top of this file.

The reasoning is in horreo's ADRs 0006 (outbox, inbox, at-least-once) and
0007 (CloudEvents envelope).

## Where the shared pieces live

| Base | Envelope package |
|---|---|
| `layered` | `<base package>.messaging` |
| `hexagonal` | `<adapters>.messaging`, where `<adapters>` is the parent of the inbound and outbound adapter packages in [layouts.md](layouts.md): `infrastructure.adapter` for `ports-and-adapters`, `adapter` for `clean`, `infrastructure` for `onion` |
| `vertical-slice` | `<base package>.shared.messaging` |
| `modular-monolith` | `<base package>.shared.messaging`, one for all modules |

In `hexagonal` this package is neither an inbound nor an outbound
adapter, so both kinds may use it without breaking the rule that keeps
them apart. It holds only what both sides share: the envelope and the
destinations. When creating it, add a `package-info.java` that says so.

## The envelope

Create it once, in the envelope package, if it does not exist yet:

```java
package <envelope package>;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/**
 * Envelope of every integration event, with the attributes of CloudEvents 1.0. It is the whole message body
 * (structured mode) on every broker.
 *
 * @param specversion CloudEvents version, always {@value #SPEC_VERSION}
 * @param id unique id of the event; consumers use it to detect duplicates
 * @param source the producing service, as {@code /<service name>}
 * @param type the event type, as the publisher's contract names it
 * @param subject id of the aggregate the event is about
 * @param time when the change happened
 * @param datacontenttype media type of {@code data}, always {@code application/json}
 * @param data the versioned payload
 */
public record EventEnvelope(String specversion, String id, String source, String type, String subject, Instant time,
        String datacontenttype, JsonNode data) {

    public static final String SPEC_VERSION = "1.0";
    public static final String MEDIA_TYPE = "application/cloudevents+json";

    public EventEnvelope {
        Objects.requireNonNull(specversion, "specversion");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(time, "time");
        Objects.requireNonNull(data, "data");
    }

    public static EventEnvelope of(String source, String type, String subject, Instant time, JsonNode data) {
        return new EventEnvelope(SPEC_VERSION, UUID.randomUUID().toString(), source, type, subject, time,
                "application/json", data);
    }
}
```

JSON is read and written with the Jackson 3 `tools.jackson.databind.json.JsonMapper`
bean that Spring Boot configures; inject it, never create a second one.
Instants are written as ISO-8601 strings, as CloudEvents requires.

The broker starters do not bring Jackson. If the project has no web
starter (which does), add it:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-jackson</artifactId>
</dependency>
```

Without it the application fails to start with "No qualifying bean of
type 'tools.jackson.databind.json.JsonMapper'".

## Names

| What | Rule | Example |
|---|---|---|
| Event type | `<base package>.<event-name>.v<major>`, event name in kebab case and past tense, unless the project has *Another format for the event type* | `io.github.corobo.shop.orders.order-placed.v1` |
| Source | `/` + `project.name` | `/orders-service` |
| Payload record | event name in camel case + `V<major>` | `OrderPlacedV1` |
| Kafka topic | `<service short name>.<aggregate>-events` | `orders.order-events` |
| RabbitMQ exchange | `<service short name>.events`, type `topic`, durable: one for all the events of the service | `orders.events` |
| RabbitMQ queue of a consumer | `<service short name>.<source>`, durable; in `vertical-slice`, `<service short name>.<feature>`, one per feature | `shipping.order-events`, `inventory.reserve-stock` |
| RabbitMQ dead-letter queue | the queue's name + `.dlq` | `shipping.order-events.dlq` |
| RabbitMQ dead-letter exchange | `<service short name>.dead-letters`, type `direct`, one for the service | `shipping.dead-letters` |

**Another format for the event type.** The types a service publishes
follow, in this order: the types it already publishes; the
`event-type` option of `messaging-publisher`
(`horreo_manifest.py get addons.messaging-publisher.event-type`, exit 1
when there is none); the rule of the table. The option is a format with
these placeholders:

| Placeholder | Value | For `OrderPlaced` of `Order` |
|---|---|---|
| `{base-package}` | The base package; the module's in a `modular-monolith` | `io.github.corobo.shop.orders` |
| `{service}` | The service short name | `orders` |
| `{event-name}` | The event in kebab case | `order-placed` |
| `{aggregate}` | The aggregate or model class in kebab case | `order` |
| `{change}` | The event in kebab case without the words of the class's name; `price-changed` for `ProductPriceChanged` of `Product` | `placed` |
| `{major}` | The major version of the payload | `1` |

A format needs `{major}`, and `{event-name}` or both `{aggregate}` and
`{change}`, so that no two events share a type; the rest is letters,
digits and `. _ : / -`. Check these rules before showing a format to the
user; `horreo_manifest.py` checks them again when it records the option.
In a `modular-monolith` only `{base-package}` names the module, and the
format is one for the whole project: never keep a module's name as fixed
text. When the user's types name the module in another way, tell them the
format cannot express it and agree on the default, or on one that does
not name the module if no two modules may have an event of the same name.

When the user gives an example instead of a format, replace each part
that is the value of a placeholder and keep the rest. For
`catalog.product.created.v1` in `catalog-service`, that is
`{service}.{aggregate}.{change}.v{major}`. Show them the format and the
type of an event of two words, and in a `modular-monolith` that of an
event of a second module, before writing anything.

With `{service}.{aggregate}.{change}.v{major}` that event is
`orders.order.placed.v1`. In the listings, `TYPE_PREFIX` is what all the
types of the class have in common before the event (`orders.order.`), and
the rest is the text of each event (`placed.v1`); leave the constant out
when they share nothing. On RabbitMQ the type is also the routing key.
The format never applies to what comes from another service, or to a
command sent to one: those types are in its contract. Changing it later
changes the contract of every event: publish a new type next to the old
one, as for a new major version.

The service short name is `project.name` without a `-service` suffix.
Topics and exchanges belong to the **publisher**: the consumer only
subscribes to them. Queues and dead-letter destinations belong to the
**consumer**.

In `Destinations`, the exchange a service publishes to is the constant
`EVENTS`; an exchange it reads from is named after its source
(`ORDER_EVENTS` for `orders.events`). The `<source>` of an exchange
`<other service>.events` is that service's short name in the singular
followed by `-events`: `order-events` for `orders.events`,
`supplier-events` for `suppliers.events`, `warehouse-events` for
`warehouse.events`. An exchange with another name gives it as a topic
does, without the producer's prefix: `order-events` for
`orders.order-events`. It gives the constant prefix, the queue
(`shipping.order-events`), the listener (`OrderEventsListener`) and the
channel (`orderEvents`).

A payload is a record of JDK types (strings, numbers, `Instant`,
`LocalDate`, `UUID`, lists and nested records). Adding an optional field
is a compatible change; removing or renaming a field, or changing its
meaning, is a new major version with a new type.

## A field that the contract requires

A consumer refuses an event without a field that its contract requires,
as it refuses one that it cannot read. Jackson does so by itself only for
a primitive. A field of an object type (`UUID`, `String`, `Instant`, a
list, a nested record) it reads as `null`, without an error, so the
payload record of a consumer marks each of them:

```java
/**
 * The part of {@code order-placed.v1} this service reads. {@code discountPercent} is null when there is none.
 */
record OrderPlacedV1(@JsonSetter(nulls = Nulls.FAIL) UUID orderId, @JsonSetter(nulls = Nulls.FAIL) List<Line> lines,
        Integer discountPercent) {

    record Line(@JsonSetter(nulls = Nulls.FAIL) String sku, int quantity) {
    }
}
```

`JsonSetter` and `Nulls` are in `com.fasterxml.jackson.annotation`, which
Jackson 3 still uses and brings: there is no dependency to add. Mark
exactly the fields, also those of a nested record, that are in `required`
of the payload schema and whose type there has no `"null"`; a primitive
needs no mark. Any other field stays without it and is read as the next
section says. A record that this service only publishes has none either.
In a record that reads several event types, mark only what all of them
require: the mark refuses an event of any of them that lacks the field.

**A contract that names a field does not require it.** "A payload with
`orderId` and `reason`", "the event carries `reason`" or a sample message
say what a field is called, not that it always comes. When the contract
comes without that list, mark only a field that it states as always
present in so many words ("always", "required", "mandatory", "must"), and
name in the summary the others that this service reads. Do not ask what
the absence of those means: a number or a `boolean` stays a primitive,
which refuses an event without it, and any other type is read as `null`.
Never add a field to `required` in `asyncapi.yaml` in order to mark it.

**An event that the project already handles gets no new mark** when
another reader (a projection, another handler) is added to its `case`: an
event that is handled today would be refused. The fields that its record
has keep the marks they have. A field added for the new reader, in that
record or in another one, has no mark and is a wrapper type and not a
primitive, which refuses the event too. Name in the summary the fields
without a mark that the contract requires.

An event in which a marked field is absent or `null` is an
`InvalidEventException` that names the field and quotes nothing:
`Invalid payload for <type>: InvalidNullException at lines.[1].sku`. No
row stays in the inbox and the use case is not called. With Kafka it goes
to the dead letters at the first attempt; with RabbitMQ after the
retries, like every event that cannot be read. An element of a list that
is itself `null` is not refused this way.

Without the mark the outcome depended on the work: some events failed in a
value object, or while a row was being looked up or stored, and ended in
the dead letters after their retries; others counted as handled, with the
`null` stored or with an `update` that matched no row, and no line in the
log.

The test goes next to the record, in the same package of the test
sources, one for each payload record that is read. Its list has every
field with the mark and every primitive, as a path in the sample:

```java
class OrderPlacedV1Test {

    private static final String COMPLETE = """
            {"orderId": "7f1c0c3e-56a5-4b8e-9a3c-1b2d3e4f5a6b", "lines": [{"sku": "SKU-1", "quantity": 2}],
             "discountPercent": 10}
            """;

    private final JsonMapper json = JsonMapper.builder().build();

    @ParameterizedTest
    @ValueSource(strings = {"/orderId", "/lines", "/lines/0/sku", "/lines/0/quantity"})
    void refusesAnEventWithoutAFieldThatTheContractRequires(String field) {
        assertThatThrownBy(() -> json.treeToValue(without(field), OrderPlacedV1.class))
                .isInstanceOf(MismatchedInputException.class)
                .hasMessageContaining(JsonPointer.compile(field).last().getMatchingProperty());
    }

    @Test
    void readsAnEventWithoutAFieldThatTheContractDoesNotRequire() {
        assertThat(json.treeToValue(without("/discountPercent"), OrderPlacedV1.class).discountPercent()).isNull();
    }

    private JsonNode without(String field) {
        var event = json.readTree(COMPLETE);
        var path = JsonPointer.compile(field);
        ((ObjectNode) event.at(path.head())).remove(path.last().getMatchingProperty());
        return event;
    }
}
```

Leave the second test out when every field of the record has the mark or
is a primitive. `JsonPointer` is in `tools.jackson.core`, `JsonNode` in
`tools.jackson.databind`, `JsonMapper` in `tools.jackson.databind.json`,
`ObjectNode` in `tools.jackson.databind.node` and
`MismatchedInputException`, which `InvalidNullException` extends, in
`tools.jackson.databind.exc`.

Built, with events without a field sent through the broker, with the mark
and without it: with Kafka, in `layered` with `cqrs` (a listener of
`generate-event-handler` and a projection) and in `vertical-slice` with
`cqrs` (a projection); with RabbitMQ, in `hexagonal` without `cqrs`, with
a field inside the elements of a list, and, with the mark only, in
`hexagonal` with `cqrs` (a projection and a listener of
`generate-event-handler`) and in `layered` with `cqrs` (a projection).
In the listener of a saga, with Kafka in `hexagonal`, a reply without the
id was sent through the broker too. With Kafka in `hexagonal` with
`cqrs`, a projection was added to two events that a saga already handled:
without a mark, a reply without the added field moved the saga on and
left a `null` in the projection; with the mark, or with a primitive, it
went to the dead letters and the saga stopped. **Not built yet:** in a
module; with RabbitMQ, in `vertical-slice` and in a listener of
`generate-event-handler` on `layered`; and, on `hexagonal` with Kafka, in
a projection of a new event.

## A field that older events do not carry

A field that the publisher added later is missing from the events sent
before, and they can still arrive (a new consumer group starts at the
oldest event kept), so its contract should not list it as `required`. A
publisher written by these skills leaves it out for as long as that
version of the event lives, and says in its `description` which events
lack it. In the payload record of the consumer such a field is a wrapper
type, never a primitive:

```java
/**
 * The part of {@code order-cancelled.v1} this service reads. {@code refundPercent} is null in older events.
 */
record OrderCancelledV1(@JsonSetter(nulls = Nulls.FAIL) UUID orderId, Integer refundPercent) {
}
```

With `int`, Jackson refuses an event in which the field is absent or
`null`, so every older event ends in the dead letters as an
`InvalidEventException`. Do not make it accept them with
`fail-on-null-for-primitives: false`: it would read the absence as a
zero.

What the absence means is part of the mapping: take it from the contract
or ask the user, and never let it become a zero that nobody chose. Give
it a name where the listener maps the payload:

```java
// Events from before the field: the order was refunded in full.
var refundPercent = cancelled.refundPercent() == null ? FULL_REFUND : cancelled.refundPercent();
```

In the payload schema of `asyncapi.yaml` the field stays out of
`required`, and its `description` says what the absence means.

A field that always comes but may be `null` is read and mapped in the same
way, without the mark of the section above. Its schema keeps it in `required`, with `"null"` in its type.

The consuming test sends one more event, a sample message without the
field (with `null` in it, if the field always comes), through the broker,
and asserts what the agreed meaning gives.
With `send` as that test has it for Kafka (for RabbitMQ it takes the event
type and the body), and helpers that read what the reaction stored:

```java
@Test
void refundsInFullWhenAnOlderEventDoesNotSayHowMuch() {
    var orderId = UUID.randomUUID();

    send(orderId, orderCancelledWithoutRefundPercent(UUID.randomUUID().toString(), orderId));

    await().atMost(Duration.ofSeconds(30)).until(() -> refundsOf(orderId) == 1);
    assertThat(refundPercentOf(orderId)).isEqualTo(100);
}
```

Built with Kafka in `hexagonal` with `cqrs` and without it, in `layered`
without `cqrs`, in `vertical-slice` with `cqrs` and in a vertical-slice
module with `cqrs`; with RabbitMQ, in `hexagonal` with `cqrs`.

## Broker bindings

The body of every message is the envelope as JSON, on both brokers.

**Kafka**

- Record key: the envelope's `subject`, so events of one aggregate keep
  their order in one partition.
- Record value: the envelope JSON as a string.
- Header `content-type`: `application/cloudevents+json`.
- Key and value use `StringSerializer` and `StringDeserializer`, the
  Spring Boot defaults.

**RabbitMQ**

- Exchange: the publisher's topic exchange.
- Routing key: the envelope's `type`, so consumers can bind to the
  events they want, for example `io.github.corobo.shop.orders.#`. When
  the producer's types share no prefix that ends in a dot, bind once per
  type: `#` only stands for whole words between dots.
- Message properties: content type `application/cloudevents+json`,
  message id = the envelope's `id`, persistent delivery.

## The contents of a message stay out of the log

An event may carry personal data, and a log is read, copied and kept by
more people than a topic is. What the generated code logs names a
message by its topic, partition and offset, or by its event id and type,
never by its key or its body.

With Kafka, Spring Boot gives its `KafkaTemplate` a listener that logs
the key and the first 100 characters of every record that cannot be
sent. That template sends the dead letters, and the relay of the outbox
gives the same listener to its own, so replace the listener once per
project, whichever messaging add-on comes first, in
`MessagingConfiguration` (create the class if there is none). Look for a
bean of the type `ProducerListener`, not for the name: a listener that is
there under another name stays, and no second one is added. If it logs
the key or the value of a record, tell the user. If there is none, add
this bean:

```java
/** Logs the topic and the error of a record that cannot be sent, without its key and its value. */
@Bean
LoggingProducerListener<Object, Object> kafkaProducerListener() {
    var listener = new LoggingProducerListener<Object, Object>();
    listener.setIncludeContents(false);
    return listener;
}
```

`LoggingProducerListener` is in `org.springframework.kafka.support`.
Its test goes with it, in the same package of the test sources. It uses
the template that Spring Boot configures, with a producer that fails, so
it needs no broker:

```java
package <the package of MessagingConfiguration>;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.common.errors.RecordTooLargeException;
import org.apache.kafka.common.serialization.Serializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.mock.MockProducerFactory;

/**
 * What the log says of a record that cannot be sent.
 */
@SpringBootTest(classes = {MessagingConfiguration.class, MessagingConfigurationTest.FailingProducer.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.kafka.admin.auto-create=false")
@ImportAutoConfiguration(KafkaAutoConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class MessagingConfigurationTest {

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    MockProducer<Object, Object> producer;

    @Test
    void logsARecordThatCannotBeSentWithoutItsContents(CapturedOutput output) {
        var sent = kafka.send("some-topic", "the-key", "the-value");
        producer.errorNext(new RecordTooLargeException("too large"));

        assertThat(sent).isCompletedExceptionally();
        assertThat(output).contains("Exception thrown when sending a message to topic some-topic")
                .doesNotContain("the-key", "the-value");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailingProducer {

        @Bean
        MockProducer<Object, Object> producer() {
            Serializer<Object> nothing = (topic, data) -> new byte[0];
            return new MockProducer<>(false, null, nothing, nothing);
        }

        @Bean
        ProducerFactory<Object, Object> producerFactory(MockProducer<Object, Object> producer) {
            return new MockProducerFactory<>(() -> producer);
        }
    }
}
```

It leaves one `ERROR` line in the output of the build, with a stack
trace: `Exception thrown when sending a message to topic some-topic`.

What the project logs itself follows the same rule, and so do its
exceptions: whoever logs one prints its message and those of its causes.

## AsyncAPI document

Each service describes the events it publishes and consumes in
`src/main/resources/asyncapi.yaml`, using AsyncAPI 3.1.0. Create the file
if it does not exist; otherwise add to it. One channel per topic or
exchange, one message per event type, and one operation per direction
(`send` for published events, `receive` for consumed ones):

```yaml
asyncapi: 3.1.0
info:
  title: orders-service events
  version: 1.0.0
  description: Integration events of orders-service, in a CloudEvents 1.0 envelope (structured mode).
defaultContentType: application/cloudevents+json
channels:
  orderEvents:
    address: orders.order-events
    description: Kafka topic. Record key is the order id.
    messages:
      orderPlacedV1:
        $ref: '#/components/messages/orderPlacedV1'
operations:
  publishOrderEvents:
    action: send
    channel:
      $ref: '#/channels/orderEvents'
    messages:
      - $ref: '#/channels/orderEvents/messages/orderPlacedV1'
components:
  messages:
    orderPlacedV1:
      name: io.github.corobo.shop.orders.order-placed.v1
      title: Order placed (v1)
      payload:
        allOf:
          - $ref: '#/components/schemas/envelope'
          - type: object
            properties:
              data:
                $ref: '#/components/schemas/orderPlacedV1'
  schemas:
    envelope:
      type: object
      required: [specversion, id, source, type, subject, time, data]
      properties:
        specversion: { type: string, const: '1.0' }
        id: { type: string }
        source: { type: string }
        type: { type: string }
        subject: { type: string }
        time: { type: string, format: date-time }
        datacontenttype: { type: string, const: application/json }
        data: { type: object }
    orderPlacedV1:
      type: object
      required: [orderId]
      properties:
        orderId: { type: string, format: uuid }
```

The document is the contract other teams read: keep each payload schema
identical to its record. A field with a closed set of values lists them
(`{ type: string, enum: [PENDING, CANCELLED] }`), and one that always
has the same value states it with `const`, as `specversion` does above.
In an event of another service that list is the publisher's and may
grow: the field is a `{ type: string }` here, with the values this
service knows in its `description`.
The envelope's `source` is the service that produced the event: in a
document with `send` operations only it may be narrowed to that service
(`source: { type: string, const: /orders-service }`); in a document
with a `receive` operation the same `envelope` schema describes events
of other services, so `source` stays a plain string. For RabbitMQ, the channel address is the
exchange name and the description states the routing key. A service has
one exchange, so it has one channel and one `send` operation for all the
events it publishes:

```yaml
channels:
  events:
    address: orders.events
    description: RabbitMQ topic exchange. The routing key is the event type.
    messages:
      orderPlacedV1:
        $ref: '#/components/messages/orderPlacedV1'
operations:
  publishEvents:
    action: send
    channel:
      $ref: '#/channels/events'
    messages:
      - $ref: '#/channels/events/messages/orderPlacedV1'
```

The channel of an exchange the service reads from is named after its
source, with a `receive` operation; its description names the queue,
the binding key and the dead-letter queue, and each message has a
`summary` of what this service does with it:

```yaml
channels:
  orderEvents:
    address: orders.events
    description: >-
      RabbitMQ topic exchange of orders-service, routed by event type. This service reads it through the queue
      shipping.order-events, bound with io.github.corobo.shop.orders.#. Messages that cannot be processed after
      the retries go to the queue shipping.order-events.dlq.
    messages:
      orderPlacedV1:
        $ref: '#/components/messages/orderPlacedV1'
operations:
  receiveOrderEvents:
    action: receive
    channel:
      $ref: '#/channels/orderEvents'
    messages:
      - $ref: '#/channels/orderEvents/messages/orderPlacedV1'
components:
  messages:
    orderPlacedV1:
      name: io.github.corobo.shop.orders.order-placed.v1
      title: Order placed (v1)
      summary: Starts the preparation of the order's shipment.
      payload:
        allOf:
          - $ref: '#/components/schemas/envelope'
          - type: object
            properties:
              data:
                $ref: '#/components/schemas/orderPlacedV1'
  schemas:
    orderPlacedV1:
      type: object
      description: Only the fields this service reads; others are ignored.
      required: [orderId]
      properties:
        orderId: { type: string, format: uuid }
```

Types in a payload schema, published or consumed: `UUID` is
`{ type: string, format: uuid }`, `String` `{ type: string }`, `Instant`
`{ type: string, format: date-time }`, `LocalDate`
`{ type: string, format: date }`, `int`
`{ type: integer, format: int32 }`, `long`
`{ type: integer, format: int64 }`, `boolean` `{ type: boolean }` and a
list `{ type: array, items: … }`. A field that may be null adds `"null"`
to its type (`{ type: [string, "null"], format: uuid }`) and `null` to
its `enum`. In the schema of a published payload
every field of the record is `required`, except one added after the event
was first published; in a consumed one, the fields this service reads that
the publisher's contract requires, except one that older events do not
carry. A contract that only names its fields requires none of them (*A
field that the contract requires*).

## Containers for the tests

Add the broker container to the `TestcontainersConfiguration` class that
`persistence` created, with the project's tag or the default one from
[versions.md](versions.md) (*A project's own versions*).

```xml
<dependency>
  <groupId>org.testcontainers</groupId>
  <artifactId>testcontainers-kafka</artifactId>
  <scope>test</scope>
</dependency>
```

```java
@Bean
@ServiceConnection
KafkaContainer kafka() {
    return new KafkaContainer("apache/kafka:4.4.0");
}
```

`KafkaContainer` is `org.testcontainers.kafka.KafkaContainer`.

```xml
<dependency>
  <groupId>org.testcontainers</groupId>
  <artifactId>testcontainers-rabbitmq</artifactId>
  <scope>test</scope>
</dependency>
```

```java
@Bean
@ServiceConnection
RabbitMQContainer rabbit() {
    return new RabbitMQContainer("rabbitmq:4.4.1-alpine");
}
```

`RabbitMQContainer` is `org.testcontainers.rabbitmq.RabbitMQContainer`.

The annotations are `org.springframework.context.annotation.Bean` and
`org.springframework.boot.testcontainers.service.connection.ServiceConnection`.
If the class already declares the container, leave it.
