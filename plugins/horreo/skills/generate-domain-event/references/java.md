# Generating an event in a Java project

How an event is recorded, mapped and published in each base. The outbox,
the relay, the sender, the envelope and `Destinations` were created by
the `messaging-publisher` add-on; this skill adds one event to them. The
names, the envelope and the contract document are described in
[java/messaging.md](java/messaging.md); package layouts in
[java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` from the manifest. The
examples add `CouponRedeemed` to a `Coupon`, published by
`coupons-service`.

What this skill writes on each base, for an event that goes to other
services:

| Base | The fact | Handed over by | Mapped and published in |
|---|---|---|---|
| `hexagonal` | A domain event record, recorded by the aggregate | The use case, through an outbound port | An adapter in `<outbound adapters>.messaging` |
| `layered` | No separate type: the model class changes only to answer a question (sections 3 and 4) | The service, calling a publisher component | `<Aggregate>Events` in `messaging.outbox` |
| `vertical-slice` | No separate type: the model class changes only to answer a question (section 4) | The handler, calling a publisher component | `<Aggregate>Events` in the feature, or in `shared.<concept>` when two features publish (section 4) |
| `modular-monolith` | As the module's base says | As the module's base says | As the module's base says, with the shared outbox |

Section 5 covers the other audience of a `modular-monolith`: events for
the other modules.

Built with Kafka: the first and the second event of an aggregate
in `hexagonal`, and there, in a spike, the two results of one operation
and then an event of another one; the first and the second event of a model class in
`layered` (a change and a creation, from one service); in
`vertical-slice`, the first event of a model class from a feature with
an endpoint, and a second event from a second feature, entered through
a listener, which moves the publisher to `shared`; a public module
event from a hexagonal module. Also in `vertical-slice`, in a project
with `cqrs` generated from scratch: the first event of the service, for a
feature whose handler test existed before it and whose model method takes
the time; a second event from that feature, published only sometimes
together with the first; and an event from a second feature, entered
through a job, which moves the publisher to `shared`. In one more
`vertical-slice` project with `cqrs`, without `rest-api`: the first event
of the service, from a feature with a handler and no entry point. And in another
`vertical-slice` project with `cqrs`, made from the shared code of
`java-vertical-slice-inventory` with the publisher's pieces added by
hand: one request with two events of one model class, the first of the
service, from two features with an endpoint (a creation and a change),
with the publisher in `shared` from the first event. In `layered`, the
event of an operation whose model method takes the time and, with `cqrs`,
`auth` and a consumer, the first event of the service, for an operation
whose service test existed before it. From a hexagonal
module of a `modular-monolith` without `cqrs`, an integration event, next
to the module's public event of the same name.

One more field in a published event, which every new event carries, was
built with Kafka in `hexagonal` with `cqrs` and without it, in `layered`
without `cqrs`, in `vertical-slice` with `cqrs` and the publisher in
`shared`, and in that hexagonal module. In `hexagonal` with `cqrs` also a
second field on the same payload, one that may be null, one in the
elements of a list, and a second version of a published event, next to
the first, with one more field in the newest of the two. One that may be
null and one in the elements of a list were also added cold in
`vertical-slice` without `cqrs`. This skill does not add a field to a
public event of a module; section 5 says what was seen when it was added
by hand.

Built with RabbitMQ: in `layered`, the first event of the service (a
change), which creates the exchange, cold, and again with `cqrs` and a
consumer, for an operation whose service test existed before it; in `vertical-slice`, a
second event from a second feature, entered through a listener, which
moves the publisher to `shared`, cold, and the first event of the
service from a feature with an endpoint, in a spike. Together with the
`messaging-publisher` add-on, in `vertical-slice` with `cqrs`, the
publisher in `shared` from the first event: two events of one model class,
from two features with an endpoint. In `hexagonal` with `cqrs`, an event
and then one more field in it, which every new event carries.

**Not built yet:** RabbitMQ on `hexagonal` without `cqrs` and inside a
module; with RabbitMQ on `layered`, a second event; an integration event
published from a layered or a vertical-slice module; a second version of
a published event on the bases other than `hexagonal` with `cqrs`, and
with RabbitMQ. One more field in a published event: on `layered` with
`cqrs`; with RabbitMQ on any base but `hexagonal`; in a layered or a
vertical-slice module; one that may be null and one in the elements of a
list, anywhere but on `hexagonal` with `cqrs` and on `vertical-slice`
without it, both with Kafka; and one in an event with more than one
version, anywhere but on `hexagonal` with `cqrs` and Kafka. On `layered`:
an event published only sometimes, a creation with `cqrs`, and a project
without `rest-api`. On `vertical-slice`: a project without
`rest-api` with RabbitMQ or without `cqrs`, stopping because the project
has no `messaging-publisher`, and, with RabbitMQ, a second event from the
feature that owns the publisher and a feature entered through a job.
Creating `MessagingConfiguration` and the first event on a contract
document without channels ran on `layered`, and with Kafka on
`vertical-slice`; a `send` channel next to a `receive` one ran on
`vertical-slice` and on `layered`.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end. The build that ended a
previous run of this or another skill counts, if nothing changed since:

```bash
./mvnw -B verify
```

Then read: the aggregate and the operation that produces the event, any
event of the same aggregate that already exists and, for an event that
goes to other services, the classes the add-on created (`EventEnvelope`,
`Destinations`, `Outbox`), `MessagingConfiguration` if there is one and
`src/main/resources/asyncapi.yaml`. A second event follows
the first one's shape exactly.

## 1. Conventions for every base

**Listings.** The listings below leave out the imports of the project's
own classes; add them. `DatabaseConfiguration`, which a `@DataJpaTest`
imports, is in the base package of the test sources; if the project does
not have it, the test imports `TestcontainersConfiguration`, from the
same package, like its other tests. Where the project already has an
event, match its style in what the listings leave open.

**Names**, from [java/messaging.md](java/messaging.md), for an event
`CouponRedeemed` of `coupons-service` with base package
`com.acme.coupons`:

| What | Value |
|---|---|
| Payload record | `CouponRedeemedV1` |
| Event type | `com.acme.coupons.coupon-redeemed.v1`, or in the project's own format: *Another format for the event type* in [java/messaging.md](java/messaging.md) |
| Source | `/coupons-service` |
| Subject | The id of the aggregate, as a string |
| Kafka topic (constant in `Destinations`) | `coupons.coupon-events`, as `COUPON_EVENTS`: one topic per aggregate |
| RabbitMQ exchange (constant in `Destinations`) | `coupons.events`: one exchange for the service, under the constant that is already there, or `EVENTS` if there is none; the routing key is the event type |

A model class with a name of several words keeps them all, in the form
each place uses: for `StockItem` of `inventory-service`, the publisher
is `StockItemEvents`, the topic `inventory.stock-item-events`, the
constant `STOCK_ITEM_EVENTS`, the bean method `stockItemEventsTopic`
and the test `StockItemEventsPublishingIntegrationTest`. The event keeps
the name the user confirmed (`StockCounted`, type `….stock-counted.v1`).

**Order between events.** With Kafka, a receiver can only count on the
order of the events of one id, which share the topic and the key. Two
aggregates of the service have two topics, and their events have no
order between them, even when one operation always follows the other: a
receiver may read the event of the second operation first. Two coupons
share the topic but not the key, and have none either. With RabbitMQ
there is one exchange, but a receiver may read it through several
queues: do not promise that order there. When a receiver could expect
it, the contract document says that there is none, in the `description`
of each channel. Built on `hexagonal` with `cqrs` and Kafka: two
aggregates with a topic each, a receiver that, held on the first event,
read the event of the second operation first, and the `description` of
both channels.

**Does the event exist already?** Look for the payload record
(`CouponRedeemedV1`) and for the type string in `asyncapi.yaml`; in
`hexagonal`, also for the domain event record.

**Payload.** A record of JDK types only: `UUID`, `String`, numbers,
`boolean`, `Instant`, `LocalDate`, lists and nested records. It carries
the id of the aggregate, when it happened, and what a receiver cannot
know otherwise. Enums of the model travel as their name in a `String`.
Its static `from` factory, shown in the base section, copies from the
model:

```java
/**
 * Payload of the event {@code CouponRedeemed}, version 1: a coupon was redeemed.
 */
record CouponRedeemedV1(UUID couponId, String code, int percentOff, Instant redeemedAt) {
}
```

**Two results of one operation**, such as `CouponRedeemed` and
`CouponRefused`, are two events written together: the operation
records or publishes one or the other, in the branch where it is decided.
Each has its payload, its mapping and its message in the contract
document, and each result gets its own test, with the assertion that the
other event was not published.

**The first event of an aggregate** also needs a destination. Do these
only if they are missing:

- With Kafka, a constant in `Destinations` and a topic bean in
  `MessagingConfiguration`. That class is in the configuration package
  in `hexagonal`, in `config` in `layered` and in `shared.messaging` in
  `vertical-slice`; if it does not exist there yet, create it as section
  3 shows:

  ```java
  /** Kafka topic of coupon events. */
  public static final String COUPON_EVENTS = "coupons.coupon-events";
  ```

  ```java
  @Bean
  NewTopic couponEventsTopic() {
      return TopicBuilder.name(Destinations.COUPON_EVENTS).partitions(3).build();
  }
  ```

  `NewTopic` is `org.apache.kafka.clients.admin.NewTopic` and
  `TopicBuilder` is `org.springframework.kafka.config.TopicBuilder`.
- With Kafka, in a project without a bean of the type `ProducerListener`
  (an older one), the bean `kafkaProducerListener` in the same class and
  its test, from *The contents of a message stay out of the log* in
  [java/messaging.md](java/messaging.md). Look for the type, not for the
  name: a listener that is there under another name stays, and no second
  one is added. If it logs the key or the value of a record, tell the
  user. The test leaves one `ERROR` line in the build.
- With RabbitMQ, the service's exchange is shared by all its events, so
  this is done once, for the first event of the service. If
  `Destinations` has no constant for the exchange the service publishes
  to, add it with its bean in `MessagingConfiguration` (the same class
  and package as for Kafka; create it as section 3 shows):

  ```java
  /** RabbitMQ exchange of the events of this service. */
  public static final String EVENTS = "coupons.events";
  ```

  ```java
  @Bean
  TopicExchange eventsExchange() {
      return new TopicExchange(Destinations.EVENTS, true, false);
  }
  ```

  `TopicExchange` is `org.springframework.amqp.core.TopicExchange`.
  Constants named after another service's exchange (`ORDER_EVENTS` for
  `orders.events`) belong to the consumer and are not this one. In
  every listing below that appends to a topic constant, the destination
  is `Destinations.EVENTS`.

**A new version of a published event** is for a change that a receiver
would notice: a field removed or renamed, or one whose type or meaning
changes. It is a new payload record (`CouponRedeemedV2`) with a new type
string (`….coupon-redeemed.v2`), published next to `V1` from the same
fact until the user says the old one can go. `V1` does not change. One
more value in a closed list needs no new version if the services that
receive the event accept it (*Contract document*, below).

**One more field in a published event** does not need a new version: a
receiver ignores a field it does not know. It is added to the newest
version of the payload, whose type string and destination stay, and so
does everything the event carried. Before writing, stop and say why if:

- the payload already has a field with that name;
- the value does not exist where the event is recorded or published: the
  model must hold it already, or the method that records or publishes
  the event must already receive it (in `hexagonal`, the method of the
  aggregate). A value that has to be stored first is a job for
  `generate-migration`. Never write a value that the code only assumes;
- the payload's schema says `additionalProperties: false`: it promised
  that no other field would come.

Then change, here for `savedCents`, a `long` that a redeemed coupon
holds:

1. In `hexagonal`, the domain event record and the place in the aggregate
   that records it. The tests that build the event stop compiling: fix
   them.
2. The payload record, with the field at the end, and its `from` factory.
   The publisher or adapter does not change, and neither do `Destinations`
   and the type string.
3. The payload schema of `asyncapi.yaml`. The field is **not** in
   `required`, also when every event carries it from now on: the events
   sent before do not have it, nor do those that wait in the outbox when
   the new release starts, and they are all of this version. It stays out
   for as long as the version lives, and the `description` says which
   events lack it, and what that means if the user said so:

   ```yaml
       couponRedeemedV1:
         type: object
         required: [couponId, code, percentOff, redeemedAt]
         properties:
           # the fields it had
           savedCents:
             type: integer
             format: int64
             description: >-
               What the coupon took off the price. Events sent before this field was added do not carry it; all
               the later ones do.
   ```

   If it may also be null in the new events, its type has `"null"` too. If
   it is in the elements of a list, it stays out of the `required` of
   `items`.
4. The tests: the one that checks that the operation records or publishes
   the event, and the publishing test of section 6, assert the value of
   the field. On `layered` and `vertical-slice` the first one does not
   change: it mocks the publisher and sees no payload. Keep what they
   asserted. The payload gets a unit test,
   in its own package of the test sources, that reads the contract:

   ```java
   package <package of the payload>;

   import static org.assertj.core.api.Assertions.assertThat;

   import java.io.IOException;
   import java.time.Instant;
   import java.util.Map;
   import org.assertj.core.api.InstanceOfAssertFactories;
   import org.junit.jupiter.api.Test;
   import org.yaml.snakeyaml.Yaml;
   import tools.jackson.databind.json.JsonMapper;

   /**
    * The payload of {@code CouponRedeemed}, version 1, against its schema in the AsyncAPI document.
    */
   class CouponRedeemedV1Test {

       /** A payload as it was sent before {@code savedCents} was added. */
       private static final String BEFORE_SAVED_CENTS = """
               {"couponId": "7d3f1c1e-0c55-4d0f-8f0e-0f4f3f1f2a10", "code": "WELCOME", "percentOff": 10,
                "redeemedAt": "2026-01-10T10:00:00Z"}
               """;

       private final JsonMapper json = JsonMapper.builder().build();

       @Test
       void theContractStillDescribesAnEventSentBeforeSavedCents() throws IOException {
           assertThat(schema().get("required")).asInstanceOf(InstanceOfAssertFactories.list(String.class))
                   .isNotEmpty()
                   .isSubsetOf(json.readTree(BEFORE_SAVED_CENTS).propertyNames());
       }

       @Test
       void theContractDescribesEveryFieldOfThePayload() throws IOException {
           var event = new CouponRedeemed(CouponId.newId(), "WELCOME", new Discount(10), 250, Instant.now());

           var payload = json.valueToTree(CouponRedeemedV1.from(event));

           assertThat(payload.get("savedCents").asLong()).isEqualTo(250);
           assertThat(schema().get("properties"))
                   .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
                   .containsOnlyKeys(payload.propertyNames());
       }

       private static Map<String, Object> schema() throws IOException {
           try (var document = CouponRedeemedV1Test.class.getResourceAsStream("/asyncapi.yaml")) {
               Map<String, Map<String, Map<String, Map<String, Object>>>> contract = new Yaml().load(document);
               return contract.get("components").get("schemas").get("couponRedeemedV1");
           }
       }
   }
   ```

   The sample is written with the fields the payload had, before changing
   it, and is never edited afterwards. If the class exists, because a
   field was added before, keep its samples and their tests, and add one
   more of each. SnakeYAML comes with `spring-boot-starter`.

   If the field is in the elements of a list, those two tests stay green
   with it in the `required` of `items`: they read the top level of the
   schema. Write these two instead, with the same `schema()`, here for
   `totalCents` in the lines of an `OrderPlaced`.
   `BEFORE_LINE_TOTAL_CENTS` is a whole payload with one line, as it was
   sent before, and `event()` builds an event with a line of 2 units at
   1200:

   ```java
   @Test
   void theContractStillDescribesALineSentBeforeTotalCents() throws IOException {
       assertThat(lineSchema().get("required")).asInstanceOf(InstanceOfAssertFactories.list(String.class))
               .isNotEmpty()
               .isSubsetOf(json.readTree(BEFORE_LINE_TOTAL_CENTS).get("lines").get(0).propertyNames());
   }

   @Test
   void theContractDescribesEveryFieldOfALine() throws IOException {
       var line = json.valueToTree(OrderPlacedV1.from(event())).get("lines").get(0);

       assertThat(line.get("totalCents").asLong()).isEqualTo(2400);
       assertThat(lineSchema().get("properties"))
               .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
               .containsOnlyKeys(line.propertyNames());
   }

   @SuppressWarnings("unchecked")
   private static Map<String, Object> lineSchema() throws IOException {
       var properties = (Map<String, Map<String, Object>>) schema().get("properties");
       return (Map<String, Object>) properties.get("lines").get("items");
   }
   ```

   If the field may be null in the new events, none of the tests above
   notices a schema that does not allow it. One more does, here for a
   `note` of an `OrderCancelled` that also carries the customer:

   ```java
   @Test
   void aNoteNobodyWroteIsSentAsNullAndTheContractSaysSo() throws IOException {
       var event = new OrderCancelled(OrderId.newId(), new CustomerId(UUID.randomUUID()),
               CancellationReason.PAYMENT_WINDOW_EXPIRED, null, Instant.now());

       var payload = json.valueToTree(OrderCancelledV1.from(event));

       assertThat(payload.get("note").isNull()).isTrue();
       assertThat(schema().get("properties")).asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
               .extractingByKey("note", InstanceOfAssertFactories.map(String.class, Object.class))
               .extractingByKey("type", InstanceOfAssertFactories.list(String.class))
               .containsExactly("string", "null");
   }
   ```

A receiver takes the field as *A field that older events do not carry* in
[java/messaging.md](java/messaging.md) says. Tell the user, in the
summary, that a receiver that refuses fields it does not know has to
change before this release goes out.

**Contract document.** In `src/main/resources/asyncapi.yaml`, following
the document that is there and
[java/messaging.md](java/messaging.md): the message under
`components.messages`, its payload schema under `components.schemas`
with exactly the fields of the record, a reference to the message in the
channel of its destination, and a reference in the `send` operation of
that channel. If the channel does not exist (first event of the
aggregate with Kafka, first event of the service with RabbitMQ), add
the channel and its `send` operation: with RabbitMQ they are `events`
and `publishEvents`, as [java/messaging.md](java/messaging.md) shows.
If a
shared part of the document describes only what was there so far (an
envelope `subject` described as "the order id", an `info.description`
that speaks only of events the service consumes), reword it to cover
the new event. Read the `summary` and every `description` of the other
messages, their schemas and their channels too, and correct what the new
event makes false, such as "a redemption is not announced" once
`CouponRedeemed` is. Only that text changes: the fields and the types of
those messages stay.

When the add-on was applied before any event existed, the document has
`channels: {}` and `operations: {}` and no `components`: replace the
empty maps with the new entries and add `components` with `messages`
and `schemas`, the `envelope` schema of
[java/messaging.md](java/messaging.md) included.

In the payload schema every field of the record is `required`, except one
added after the event was first published (*One more field in a published
event*), and the types are:

| Java | Schema |
|---|---|
| `UUID` | `{ type: string, format: uuid }` |
| `String` | `{ type: string }` |
| `String` holding an enum's name | `{ type: string, enum: [<every constant of the enum>] }` |
| `Instant` | `{ type: string, format: date-time }` |
| `LocalDate` | `{ type: string, format: date }` |
| `int` | `{ type: integer, format: int32 }` |
| `long` | `{ type: integer, format: int64 }` |
| `boolean` | `{ type: boolean }` |
| A field that may be null | The schema of its type with `"null"` in the type: `{ type: [string, "null"], format: uuid }`. It stays in `required`, because the payload always carries it, unless it was added after the event was first published; an `enum` lists `null` too (`enum: [X, null]`, not `const`, for a single value) |
| A field that always carries the same value | The schema of its type with `const: <the value>` |

A closed set of values is part of the contract: list the enum's
constants as they are written in Java, so a receiver knows every value
it can get. A value added to the enum later goes in this list too, in the
same version of the event, once the contracts of the services that receive
it have been read and they accept it. This skill does not make that
change: it is made by hand.

```yaml
        reason:
          type: string
          enum: [CUSTOMER_REQUEST, PAYMENT_WINDOW_EXPIRED]
```

`const` is what the envelope of [java/messaging.md](java/messaging.md)
uses for `specversion`; that file also says when the envelope's
`source` may be declared that way. Keep the `enum` and `const` an
existing schema already has when the document is edited.

Nothing in the build reads this document, so a mistake in it goes
unnoticed: compare each schema with its record by eye before finishing.
Write a `description` on a line of its own, never inside `{ … }`: a comma
ends it there, and the rest becomes another key of a document that is
still valid YAML.

**When it happened.** The time of the event is the time the operation
ran, read from a `java.time.Clock` that the use case, service or
handler takes in its constructor (see
[java/use-case-wiring.md](java/use-case-wiring.md) for the bean in
`hexagonal`, and sections 3 and 4 for the other bases).

- In `hexagonal` the aggregate records the event, so its method needs
  the time: if it does not receive one yet, give it an `Instant now`
  parameter, have the use case pass `clock.instant()`, and fix the
  callers and tests that stop compiling.
- In `layered` and `vertical-slice` the model class does not change for
  an event. If its method already takes the time, read the clock once
  and pass the same instant to the model and to the publisher; if it
  does not, pass `clock.instant()` to the publisher only. The exception
  is a question only the model can answer: whether it changed anything,
  or whether a second event is true (section 4).

Do not add a field or a column for the time unless the user wants it
stored.

## 2. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md).

### The domain event

A record in the domain package, in domain types, implementing the sealed
interface of the aggregate's events:

```java
package <domain>;

import java.time.Instant;

/**
 * A coupon was redeemed.
 */
public record CouponRedeemed(CouponId couponId, String code, Discount discount, Instant occurredAt)
        implements CouponEvent {
}
```

If the aggregate already has events, add the record to the `permits`
clause of the interface. The compiler then points at every `switch` that
must handle it.

**First event of the aggregate.** Create the interface. Its two
accessors are what the envelope needs from any event, so name the id
accessor after the aggregate:

```java
package <domain>;

import java.time.Instant;

/**
 * Something that happened to a coupon, recorded by the aggregate.
 */
public sealed interface CouponEvent permits CouponRedeemed {

    CouponId couponId();

    Instant occurredAt();
}
```

and make the aggregate collect its events:

```java
private final List<CouponEvent> events = new ArrayList<>();

/**
 * Returns the events recorded since the last call and forgets them.
 */
public List<CouponEvent> pullEvents() {
    var pulled = List.copyOf(events);
    events.clear();
    return pulled;
}
```

`restore` records nothing. If the project has `persistence`, the
aggregate's persistence adapter test compares a restored aggregate with
the saved one: add `.ignoringFields("events")` to that comparison.

**Recording.** In the aggregate, after the rule passed and the state
changed:

```java
public void redeem(Instant now) {
    // the existing checks
    redeemedAt = now;
    events.add(new CouponRedeemed(id, code, discount, now));
}
```

An event of creation is recorded in the factory, on the new object:

```java
var coupon = new Coupon(id, code, discount, expiresAt, null);
coupon.events.add(new CouponIssued(id, code, now));
return coupon;
```

From then on every test that builds the aggregate through the factory
starts with that event pending, in the aggregate's tests and in the use
case tests alike. Wherever such a test asserts on events, call
`pullEvents()` on the object once after setting it up.

Add to the aggregate's unit test:

```java
@Test
void redeemingRecordsACouponRedeemedEvent() {
    var coupon = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NEXT_WEEK, NOW);
    coupon.redeem(NOW);

    assertThat(coupon.pullEvents()).singleElement().isInstanceOfSatisfying(CouponRedeemed.class,
            redeemed -> assertThat(redeemed.occurredAt()).isEqualTo(NOW));
    assertThat(coupon.pullEvents()).isEmpty();
}
```

An existing test that builds the aggregate and then checks events must
call `pullEvents()` first to discard the ones recorded while setting up.

### Handing over

The use cases hand the events to an outbound port, one per aggregate,
right after saving:

```java
package <outbound ports>;

import java.util.List;

/**
 * Hands the events recorded by a coupon over for publication, in the same transaction as the change.
 */
public interface CouponEventPublisher {

    void publish(List<CouponEvent> events);
}
```

```java
coupons.save(coupon);
events.publish(coupon.pullEvents());
```

**First event of the aggregate.** Create the port, and for every use
case that records an event, which is each one that calls the method of
the aggregate where the event is recorded:

- add the port to the constructor and the two lines above (where the use
  case creates unless the thing exists, the second line goes in an
  `if (coupons.saveIfAbsent(coupon))`: a repeat stores nothing, and must
  not announce it);
- add the parameter to its bean method in `UseCaseConfiguration`
  (see [java/use-case-wiring.md](java/use-case-wiring.md));
- add a recording fake to its test, and assert what was handed over
  where the use case produces an event.

A use case that saves the aggregate without recording an event does not
change: it would hand over an empty list.

The fake goes with the other fakes, in the test package that is the
parent of the ports and use cases:

```java
/**
 * Fake of {@link CouponEventPublisher} that records what was handed over.
 */
public class RecordingCouponEventPublisher implements CouponEventPublisher {

    private final List<CouponEvent> published = new ArrayList<>();

    @Override
    public void publish(List<CouponEvent> events) {
        published.addAll(events);
    }

    public List<CouponEvent> published() {
        return List.copyOf(published);
    }
}
```

```java
assertThat(events.published()).singleElement().isInstanceOf(CouponRedeemed.class);
```

If the port exists, the use case that produces the new event gains an
assertion and, if it recorded none until now, the port as above.

### Mapping and publishing

In `<outbound adapters>.messaging`, package-private. The payload record
of section 1, with its factory:

```java
static CouponRedeemedV1 from(CouponRedeemed event) {
    return new CouponRedeemedV1(event.couponId().value(), event.code(), event.discount().percent(),
            event.occurredAt());
}
```

The adapter implements the port. If it exists, add one `case` to its
`switch`; otherwise create it:

```java
package <outbound adapters>.messaging;

import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Maps the domain events of a coupon to their published contracts and appends them to the outbox.
 */
@Component
class CouponEventsOutboxAdapter implements CouponEventPublisher {

    private static final String SOURCE = "/coupons-service";
    private static final String TYPE_PREFIX = "com.acme.coupons.";

    private final Outbox outbox;
    private final JsonMapper json;

    CouponEventsOutboxAdapter(Outbox outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void publish(List<CouponEvent> events) {
        for (var event : events) {
            var envelope = switch (event) {
                case CouponRedeemed redeemed -> envelope("coupon-redeemed.v1", redeemed, CouponRedeemedV1.from(redeemed));
            };
            outbox.append(Destinations.COUPON_EVENTS, envelope);
        }
    }

    private EventEnvelope envelope(String type, CouponEvent event, Object payload) {
        return EventEnvelope.of(SOURCE, TYPE_PREFIX + type, event.couponId().value().toString(), event.occurredAt(),
                json.valueToTree(payload));
    }
}
```

The `switch` has no `default`: over a sealed type, a new event that is
not mapped does not compile. With RabbitMQ the destination is the
exchange constant instead of a topic.

The listings of this reference write the default type. With a format of
the project's own, `TYPE_PREFIX`, the text of each event and the types in
the tests and in `asyncapi.yaml` follow it.

## 3. Base `layered`

There is no separate domain event: the service that performs the
operation says what happened to a publisher component, inside its
`@Transactional` method. The model class changes only when it has to
say whether it changed anything or whether a second event is true
(*Handing over*, below).

| Piece | Package |
|---|---|
| `<Aggregate>Events` and the payload records | `<base package>.messaging.outbox` |
| `MessagingConfiguration`, `ClockConfiguration` | `<base package>.config` |

### The payload and the publisher

The payload record of section 1, package-private, with a factory that
copies from the model object. What the model does not hold, such as the
time, is a parameter:

```java
package <base package>.messaging.outbox;

import java.time.Instant;
import java.util.UUID;

/**
 * Payload of the event {@code CouponRedeemed}, version 1: a coupon was redeemed.
 */
record CouponRedeemedV1(UUID couponId, String code, int percentOff, Instant redeemedAt) {

    static CouponRedeemedV1 from(Coupon coupon, Instant redeemedAt) {
        return new CouponRedeemedV1(coupon.getId(), coupon.getCode(), coupon.getDiscount().percent(), redeemedAt);
    }
}
```

The publisher has one public method per event, named as the event
without the name of the model class, starting in lowercase: `redeemed`
for `CouponRedeemed`, `created` for `ProductCreated`, `priceChanged`
for `PriceChanged`. If the component exists, add the record and one method;
otherwise this is the **first event of the model class**: create it.

```java
package <base package>.messaging.outbox;

import java.time.Instant;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes what happens to coupons, through the outbox.
 */
@Component
public class CouponEvents {

    private static final String SOURCE = "/coupons-service";
    private static final String TYPE_PREFIX = "com.acme.coupons.";

    private final Outbox outbox;
    private final JsonMapper json;

    CouponEvents(Outbox outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    public void redeemed(Coupon coupon, Instant now) {
        append("coupon-redeemed.v1", coupon, now, CouponRedeemedV1.from(coupon, now));
    }

    private void append(String type, Coupon coupon, Instant now, Object payload) {
        outbox.append(Destinations.COUPON_EVENTS, EventEnvelope.of(SOURCE, TYPE_PREFIX + type,
                coupon.getId().toString(), now, json.valueToTree(payload)));
    }
}
```

The first event also needs the destination of section 1. If
`<base package>.config` has no `MessagingConfiguration` yet, create it
for the topic bean and, with Kafka and only if section 1 asks for it, the
bean `kafkaProducerListener` with its test:

```java
package <base package>.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Topics this service publishes to.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    @Bean
    NewTopic couponEventsTopic() {
        return TopicBuilder.name(Destinations.COUPON_EVENTS).partitions(3).build();
    }
}
```

With RabbitMQ, for the exchange bean:

```java
package <base package>.config;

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

### Handing over

In the service, after the model method succeeded. Here the model
method takes the time, so the clock is read once and the same instant
goes to the model and to the event:

```java
@Transactional
public Coupon redeem(UUID id) {
    var coupon = get(id);
    var now = clock.instant();
    coupon.redeem(now);
    events.redeemed(coupon, now);
    return coupon;
}
```

When the model method takes no time (here a `Product` whose
`changePrice(long)` has no such parameter), only the publisher gets it:

```java
@Transactional
public Product changePrice(UUID id, long priceCents) {
    var product = get(id);
    product.changePrice(priceCents);
    events.priceChanged(product, clock.instant());
    return product;
}
```

A creation publishes what `save` returned (when the model takes no
time, `events.issued(coupon, clock.instant())` after the `save`):

```java
@Transactional
public Coupon issue(String code, int percentOff, Instant expiresAt) {
    var now = clock.instant();
    var coupon = coupons.save(new Coupon(UUID.randomUUID(), code, new Discount(percentOff), expiresAt, now));
    events.issued(coupon, now);
    return coupon;
}
```

A method that creates unless the thing exists publishes only when its
`insertIfAbsent(…)` returned `1`: a repeat stores nothing, and must not
announce it. The same holds for any operation that publishes only
sometimes: the model says whether it changed something, or whether a
second event is true, and the service calls the publisher only then, as
section 4 says for a handler (*Handing over* and *The second feature*).

**First event of the model class.** Add the publisher to the service's
constructor, and a `java.time.Clock` if the service has none (show the
diff). Only the method that produces the event calls the publisher;
the other methods of the service do not change. If the project declares
no `Clock` bean, add one in `config`:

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

Tests that mock the service, such as a controller's `@WebMvcTest`, are
not affected by the new constructor.

### The service test

In the test package of the service, against the container database: the
repository is real and the publisher is a `@MockitoBean`, because a
`@DataJpaTest` does not load the outbox. If the test class exists, keep
its tests and add the `@MockitoBean` field and the test methods. If the
service takes its `Clock` with this event, add `NOW`, the nested
`FixedClock` and its entry in `@Import` too: a `@DataJpaTest` has no
clock, and without either bean the context no longer starts and every
test of the class fails. If there is no test class, create it:

```java
package <base package>.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.then;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@DataJpaTest
@Import({DatabaseConfiguration.class, CouponService.class, CouponServiceTest.FixedClock.class})
class CouponServiceTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    CouponService service;

    @Autowired
    CouponRepository coupons;

    @MockitoBean
    CouponEvents events;

    @Test
    void redeemingPublishesCouponRedeemed() {
        var coupon = coupons.saveAndFlush(
                new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW));

        service.redeem(coupon.getId());

        assertThat(coupon.getRedeemedAt()).isEqualTo(NOW);
        then(events).should().redeemed(coupon, NOW);
    }

    @Test
    void aRedemptionThatIsRefusedPublishesNothing() {
        var coupon = new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW);
        coupon.redeem(NOW);
        coupons.saveAndFlush(coupon);

        assertThatThrownBy(() -> service.redeem(coupon.getId())).isInstanceOf(CouponAlreadyRedeemedException.class);

        then(events).shouldHaveNoInteractions();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
```

- Model classes have no `equals`, so the mock compares the object by
  identity. That works here because `saveAndFlush` returns the instance
  the service then loads in the same transaction. For a creation, verify
  with what the service returned:
  `var coupon = service.issue(…); then(events).should().issued(coupon, NOW);`.
  With `cqrs` it returns only the id: match the object by its content, as
  *The handler test* of section 4 does.
- Leave out `FixedClock` only if the service takes no clock.
- The second test is for an operation that can refuse: assert the
  exception it really throws (`InvalidValueException`, or a plain
  `IllegalArgumentException` in a project without that class, when the
  model has no exception for the rule). When the operation can end
  without the event being true and without failing (a reservation that
  is rejected and recorded as such), assert that outcome and
  `shouldHaveNoInteractions()`. Leave the test out when nothing can
  refuse.

### The publishing test

`<Aggregate>EventsPublishingIntegrationTest`, in the base package of
the test sources, through the service. The notes of section 6 apply.

```java
package <base package>;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.ConsumerFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * Changes coupons through the service and reads the events the relay sends to Kafka.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CouponEventsPublishingIntegrationTest {

    @Autowired
    CouponService service;

    @Autowired
    CouponRepository coupons;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JsonMapper json;

    @Test
    void publishesCouponRedeemedInTheEnvelope() {
        var now = Instant.now();
        var coupon = coupons.save(
                new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), now.plus(Duration.ofDays(7)), now));
        var key = coupon.getId().toString();

        try (var consumer = consumers.createConsumer("coupon-redeemed-test", null, null, fromTheStart())) {
            consumer.subscribe(List.of(Destinations.COUPON_EVENTS));
            service.redeem(coupon.getId());

            var received = new ArrayList<EventEnvelope>();
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (record.key().equals(key)) {
                        received.add(json.readValue(record.value(), EventEnvelope.class));
                    }
                }
                assertThat(received).extracting(EventEnvelope::type)
                        .containsExactly("com.acme.coupons.coupon-redeemed.v1");
            });

            var redeemed = received.getFirst();
            assertThat(redeemed.specversion()).isEqualTo("1.0");
            assertThat(redeemed.source()).isEqualTo("/coupons-service");
            assertThat(redeemed.subject()).isEqualTo(key);
            assertThat(redeemed.data().get("percentOff").asInt()).isEqualTo(10);
        }
    }

    private static Properties fromTheStart() {
        var properties = new Properties();
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return properties;
    }
}
```

A second event of the same model class is a second test method with
its own consumer group name, unless it follows the first one in the
same flow (section 6). When the operation is a creation there is
no set-up: subscribe first, call the service inside the `try` and take
the key from what it returns:

```java
try (var consumer = consumers.createConsumer("coupon-issued-test", null, null, fromTheStart())) {
    consumer.subscribe(List.of(Destinations.COUPON_EVENTS));
    var coupon = service.issue("WELCOME", 10, Instant.now().plus(Duration.ofDays(7)));
    var key = coupon.getId().toString();
```

With RabbitMQ the test binds a queue of its own to the service's
exchange and reads from it:

```java
package <base package>;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.json.JsonMapper;

/**
 * Changes coupons through the service and reads the events the relay sends to RabbitMQ.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CouponEventsPublishingIntegrationTest {

    private static final String QUEUE = "coupon-events-publishing-test";

    @Autowired
    CouponService service;

    @Autowired
    CouponRepository coupons;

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
    void publishesCouponRedeemedInTheEnvelope() {
        var now = Instant.now();
        var coupon = coupons.save(
                new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), now.plus(Duration.ofDays(7)), now));
        var key = coupon.getId().toString();

        service.redeem(coupon.getId());

        var received = new ArrayList<Message>();
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            for (var message = rabbit.receive(QUEUE, 500); message != null; message = rabbit.receive(QUEUE, 500)) {
                if (envelope(message).subject().equals(key)) {
                    received.add(message);
                }
            }
            assertThat(received).extracting(message -> message.getMessageProperties().getReceivedRoutingKey())
                    .containsExactly("com.acme.coupons.coupon-redeemed.v1");
        });

        var message = received.getFirst();
        var redeemed = envelope(message);
        assertThat(message.getMessageProperties().getContentType()).isEqualTo(EventEnvelope.MEDIA_TYPE);
        assertThat(message.getMessageProperties().getMessageId()).isEqualTo(redeemed.id());
        assertThat(redeemed.specversion()).isEqualTo("1.0");
        assertThat(redeemed.source()).isEqualTo("/coupons-service");
        assertThat(redeemed.type()).isEqualTo("com.acme.coupons.coupon-redeemed.v1");
        assertThat(redeemed.data().get("percentOff").asInt()).isEqualTo(10);
    }

    private EventEnvelope envelope(Message message) {
        return json.readValue(new String(message.getBody(), StandardCharsets.UTF_8), EventEnvelope.class);
    }
}
```

- One queue per test class, declared before each test so that it is
  bound **before** the change: the broker drops what reaches an exchange
  with no queue bound. Declaring it again does nothing.
- `new Queue(name)` is durable, not exclusive and not auto-delete, which
  is what RabbitMQ 4 accepts and what survives a `receive`. It outlives
  the test and receives the events of every test that shares the
  application context, so the test keeps only the messages whose
  `subject` is the id it works with.
- The routing key is the event type. `rabbit.receive(QUEUE, 500)`
  returns `null` when the queue stays empty for half a second.
- A second event of the same model class is a second test method that
  uses the same queue. A creation has no set-up: call the service and
  take the key from what it returns.

## 4. Base `vertical-slice`

As `layered`, with the handler of the feature in the place of the
service: read section 3 first. The payload record, the publisher
component, the hand-over and the handler test are the ones shown there;
this section says where they go and what differs.

| Piece | Package |
|---|---|
| `<Aggregate>Events` and its payload records, while one feature publishes events of that model class | `<base package>.features.<feature>`, package-private |
| The same, from the second feature that publishes events of that model class, or from the first event when the request already has events of several features | `<base package>.shared.<concept>`, next to the model class |
| `MessagingConfiguration` (create it as in section 3 if neither add-on left one) | `<base package>.shared.messaging` |
| `ClockConfiguration` | `<base package>.shared.config` |

### The publisher in the feature

The first event of a model class starts in the feature whose handler
produces it, unless the request already has events of that class from
several features (*Several features from the start*, below). Everything
is package-private, the methods included:

```java
package <base package>.features.redeemcoupon;

import java.time.Instant;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes what happens to coupons, through the outbox.
 */
@Component
class CouponEvents {

    private static final String SOURCE = "/coupons-service";
    private static final String TYPE_PREFIX = "com.acme.coupons.";

    private final Outbox outbox;
    private final JsonMapper json;

    CouponEvents(Outbox outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    void redeemed(Coupon coupon, Instant now) {
        append("coupon-redeemed.v1", coupon, now, CouponRedeemedV1.from(coupon, now));
    }

    private void append(String type, Coupon coupon, Instant now, Object payload) {
        outbox.append(Destinations.COUPON_EVENTS, EventEnvelope.of(SOURCE, TYPE_PREFIX + type,
                coupon.getId().toString(), now, json.valueToTree(payload)));
    }
}
```

`Outbox` is in `<base package>.shared.messaging.outbox`; `EventEnvelope`
and `Destinations` in `<base package>.shared.messaging`. The payload
record is the one of section 3, in the feature's package. The subject
is the id of the model object as a string, whatever its type:
`coupon.getId().toString()` for a `UUID`, `item.getSku()` for a natural
key that is already a `String`.

### Handing over

The handler takes the publisher and a `Clock` in its constructor (show
the diff) and calls the publisher inside its `@Transactional` method,
after the model method succeeded and the object was saved:

```java
@Transactional
RedeemedCoupon redeem(UUID id) {
    var coupon = coupons.findById(id).orElseThrow(() -> new CouponNotFoundException(id));
    var now = clock.instant();
    coupon.redeem(now);
    events.redeemed(coupon, now);
    return new RedeemedCoupon(coupon.getId(), coupon.getRedeemedAt());
}
```

When the model method takes no time, pass `clock.instant()` to the
publisher only, as section 3 shows. If the handler read the time with
`Instant.now()`, replace it with one instant read from the clock at the
top of the method. A handler that finds or creates the object and saves
it hands over the object it holds, after `save` (one that uses
`insertIfAbsent(…)`, only if it returned `1`). A handler that changes
several objects of the model class calls the publisher once for each,
after saving them; a private method of the handler may gain parameters
for that. When the operation may change nothing and not fail (a job's
handler checks its condition again), the model method returns whether it
changed something, and the handler calls the publisher only then; a
model method that does not say it yet is changed to, with its unit test,
and shown as a diff. If the project declares no `Clock` bean, add the
`ClockConfiguration` of section 3 in `<base package>.shared.config` (its
comment says "handlers").

### The second feature: moving the publisher to `shared`

When a feature must publish an event of a model class whose publisher
lives in another feature, features may not depend on each other: move
the publisher and its payload records to the package of the model class
in `shared`, and show the move as a diff.

- The files move: nothing of them stays in the feature, or there would
  be two beans.
- `CouponEvents` becomes `public`, and so do its event methods. Its
  constructor and the payload records stay package-private.
- The imports of the model class disappear from the moved files (same
  package now); the handlers and handler tests that use the publisher
  import it from `shared.<concept>`.
- The new event is a new payload record and a new method there; data the
  model object does not hold is a parameter of the method
  (`reserved(StockItem item, int quantity, UUID orderId, Instant now)`).
- Type strings, the destination and the contract document do not change
  for the events already published.

**Several features from the start.** When the request already has events
of one model class that different features publish, there is nothing to
move: write the publisher in `shared.<concept>` with the first event. The
final state is the one of the move. The component is the listing of
section 3, with the class and its event methods `public` and the
constructor package-private; it and the payload records, package-private
too, go next to the model class, and the handlers and handler tests
import it from there. Reword the `package-info.java` of that package if
it lists what the package holds. The events are still written one at a
time: the first one creates the publisher with its own method, and the
next one adds its record and its method. This was built with `cqrs` and,
with Kafka, without it.

A second event from the feature that already owns the publisher moves
nothing: the record and the method are added in the feature, and the
handler calls the method after the one of the first event. When the
second event is true only sometimes, the model answers the question
(`if (coupon.takesEverythingOff())`) and the handler does not calculate
it; a model that does not say it yet is changed to, with its unit test,
and shown as a diff.

### The handler test

In the feature's test package, as the service test of section 3, with
the handler in the `@Import` and the publisher as a `@MockitoBean`. A
handler that loads the object the test saved is verified with that
object, as there. A test class that already exists keeps its tests and
gains what the service test of section 3 gains; with `cqrs`, a
handler that returns nothing has no result to assert. A handler that
builds the object itself, or saves a new one with an id it was given,
hands over an instance the test never held: match it by its content
instead.

```java
@Test
void redeemingPublishesCouponRedeemed() {
    var coupon = coupons.saveAndFlush(
            new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW));

    assertThat(handler.redeem(coupon.getId())).isEqualTo(new RedeemedCoupon(coupon.getId(), NOW));

    then(events).should().redeemed(coupon, NOW);
}
```

```java
then(events).should().counted(assertArg(item -> assertThat(item.getSku()).isEqualTo(sku)), eq(NOW));
```

`assertArg` and `eq` are static methods of
`org.mockito.ArgumentMatchers`; when one argument is a matcher, all of
them must be.

When one operation may publish two events, the test where only the first
one is true ends with `then(events).shouldHaveNoMoreInteractions()`, and
another test verifies both.

### The publishing test

Handlers are package-private, so the test in the base package cannot
call them. `<Aggregate>EventsPublishingIntegrationTest` goes through
the entry point of the feature, as the project's other integration
tests do, and reads the topic as in section 6:

```java
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CouponEventsPublishingIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    CouponRepository coupons;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JsonMapper json;

    @Test
    void publishesCouponRedeemedInTheEnvelope() {
        var now = Instant.now();
        var coupon = coupons.save(new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), now.plus(Duration.ofDays(7)), now));
        var key = coupon.getId().toString();

        try (var consumer = consumers.createConsumer("coupon-redeemed-test", null, null, fromTheStart())) {
            consumer.subscribe(List.of(Destinations.COUPON_EVENTS));
            assertThat(mvc.post().uri("/coupons/{id}/redemption", coupon.getId())).hasStatus(HttpStatus.NO_CONTENT);

            var received = new ArrayList<EventEnvelope>();
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (record.key().equals(key)) {
                        received.add(json.readValue(record.value(), EventEnvelope.class));
                    }
                }
                assertThat(received).extracting(EventEnvelope::type)
                        .containsExactly("com.acme.coupons.coupon-redeemed.v1");
            });

            var redeemed = received.getFirst();
            assertThat(redeemed.specversion()).isEqualTo("1.0");
            assertThat(redeemed.source()).isEqualTo("/coupons-service");
            assertThat(redeemed.subject()).isEqualTo(key);
            assertThat(redeemed.data().get("percentOff").asInt()).isEqualTo(10);
        }
    }

    private static Properties fromTheStart() {
        var properties = new Properties();
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return properties;
    }
}
```

- `AutoConfigureMockMvc` is in
  `org.springframework.boot.webmvc.test.autoconfigure` and
  `MockMvcTester` in `org.springframework.test.web.servlet.assertj`.
  Write the request the endpoint of the feature really takes (method,
  path, body) and the status it really answers.
- A feature entered through a `<Feature>Listener` is driven by sending
  the envelope it consumes to its source topic with a
  `KafkaTemplate<String, String>`, as the project's consuming test does,
  with a new envelope `id` each time so that the inbox lets it through.
  Write the envelope JSON in this test; do not share a helper with the
  other test.
  Set the state up first through another feature or the repository.
- A feature entered through a `<Feature>Job` is driven by calling the
  job, which the integration tests stop from running on its own
  (`add-scheduled-jobs`). The job is package-private, so this event has a
  test class of its own in the feature's test package,
  `<Feature>PublishingIntegrationTest`: the listing above without
  `@AutoConfigureMockMvc` and the `MockMvcTester`, with the job injected.
  Save the object through the repository, call `job.run()` in the place
  of the request, and keep only the records of its key: the job also
  works on the rows that other tests left.
- A feature that has a handler and no entry point yet, because
  `generate-endpoint` comes later, is driven by calling the handler. The
  handler is package-private too, so the test is the one of a job, in the
  same package and with the same name, with the handler injected and
  called in the place of the request. Built once, with Kafka and `cqrs`:
  the test passed before `rest-api` was applied, after it, and unchanged
  once the feature had its endpoint. Leave it where it is then.
- When the set-up itself publishes an event of the same model object
  (the stock was counted through its endpoint before it is reserved), or
  the operation publishes two, assert the whole sequence in order:
  `containsExactly("….stock-counted.v1", "….stock-reserved.v1")`, and
  read the new event with `received.getLast()`.
- A second event is a second test method with its own consumer group
  name, which may assert a sequence as above.

With RabbitMQ the test is the one of section 3 for RabbitMQ (the queue
bound in a `@BeforeEach`, the loop over `rabbit.receive`, the
`envelope` method and its imports), with `@AutoConfigureMockMvc` and the
request in the place of the service call:

```java
@Test
void publishesCouponRedeemedInTheEnvelope() {
    var now = Instant.now();
    var coupon = coupons.save(new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), now.plus(Duration.ofDays(7)), now));
    var key = coupon.getId().toString();

    assertThat(mvc.post().uri("/coupons/{id}/redemption", coupon.getId())).hasStatus(HttpStatus.NO_CONTENT);

    var received = new ArrayList<Message>();
    await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
        for (var message = rabbit.receive(QUEUE, 500); message != null; message = rabbit.receive(QUEUE, 500)) {
            if (envelope(message).subject().equals(key)) {
                received.add(message);
            }
        }
        assertThat(received).extracting(message -> message.getMessageProperties().getReceivedRoutingKey())
                .containsExactly("com.acme.coupons.coupon-redeemed.v1");
    });

    var redeemed = envelope(received.getFirst());
    assertThat(redeemed.source()).isEqualTo("/coupons-service");
    assertThat(redeemed.data().get("percentOff").asInt()).isEqualTo(10);
}
```

- A feature entered through a `<Feature>Listener` is driven by sending
  the envelope it consumes to its source exchange, with the event type
  as the routing key and a new envelope `id` each time:

  ```java
  rabbit.send(Destinations.ORDER_EVENTS, "com.acme.orders.order-placed.v1", MessageBuilder
          .withBody(body.getBytes(StandardCharsets.UTF_8))
          .setContentType("application/cloudevents+json")
          .build());
  ```

  `body` is the envelope JSON, written in this test. `MessageBuilder` is
  in `org.springframework.amqp.core`.
- A sequence is asserted on the routing keys, in order:
  `containsExactly("….stock-counted.v1", "….stock-reserved.v1")`, and the
  new event is `envelope(received.getLast())`.
- A second event is a second test method that uses the same queue.

## 5. Base `modular-monolith`

First settle the audience with the user:

| Who must know | What to write |
|---|---|
| Other modules of this application | A **public event of the module** (below). No add-on is needed |
| Other services | An integration event: follow section 2, 3 or 4 for the module's base, with the differences at the end of this section |
| Both | Both; they are different types with different lifetimes |

### A public event of the module

A record in the **module package itself**, which is the module's public
API, written with JDK types only so that listeners depend on nothing
internal:

```java
package <base package>.coupons;

import java.time.Instant;
import java.util.UUID;

/**
 * Published when a coupon has been redeemed. Part of the module's public API: other modules may listen to it.
 */
public record CouponRedeemed(UUID couponId, String code, int percentOff, Instant redeemedAt) {
}
```

It has no version suffix: publisher and listeners are compiled together,
so a listener that no longer fits breaks the build. The events that wait
in the publication registry when a new release starts were written by the
one before, though.

This skill does not add a field to a public event that exists: it stops
and says where the event is. Who adds it by hand puts it at the end of
the record with a wrapper type (`Integer`, never `int`), because the
events that wait were written without it. That was done by hand twice, in
a hexagonal module without `cqrs`. Both had
`republish-outstanding-events-on-restart: true`. With `Integer`, a
pending event was delivered at the first start of the new release. With
`int`, the first start failed and the next one came up without
delivering it; in one of the two, a later release with `Integer` did
not deliver it either. The build stays green with an `int`: no test of
this reference notices it.

**In a hexagonal module** the use case tells an outbound port what
happened, and an adapter in `<outbound adapters>.events` builds the
public event and publishes it in process:

```java
package <outbound ports>;

/**
 * Tells the rest of the application what happened to coupons.
 */
public interface CouponEvents {

    void redeemed(Coupon coupon);
}
```

```java
package <outbound adapters>.events;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publishes the module's public events to the other modules.
 */
@Component
class CouponEventsAdapter implements CouponEvents {

    private final ApplicationEventPublisher events;

    CouponEventsAdapter(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    public void redeemed(Coupon coupon) {
        events.publishEvent(new CouponRedeemed(coupon.id().value(), coupon.code(), coupon.discount().percent(),
                coupon.redeemedAt()));
    }
}
```

The use case that produces the event calls `events.redeemed(coupon)`
after saving (where it creates unless the thing exists, only if
`saveIfAbsent` returned `true`); the port is added to its constructor, to its bean method
and to its test, where a small fake or a lambda records what it was
told. Other use cases of the aggregate are not touched. There is one
such port and adapter per aggregate: if this aggregate's exist, add one
method to each. Data the aggregate does not hold, such as the time the
operation ran, is a second parameter of the port method
(`redeemed(Coupon coupon, Instant at)`), passed by the use case from
its `Clock`.

A module event has no payload version, no envelope, no contract
document and no broker: sections 1 and 6 do not apply to it, and the
test below is the whole verification. A new `<outbound adapters>.events` package gets a
`package-info.java`.

**In a layered or vertical-slice module** the service or handler takes
an `ApplicationEventPublisher` and calls `publishEvent(new …)` inside
its transaction; where it creates unless the thing exists, only if
`insertIfAbsent(…)` returned `1`.

With the `persistence` add-on the event publication registry stores the
event in the publisher's transaction and delivers it to listeners after
the commit. Nothing listens yet: `generate-event-handler` adds the
listener in the module that must react.

**Test.** In the module's test package, a module test that performs the
operation and observes the event:

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@RecordApplicationEvents
class CouponEventsIntegrationTest {

    @Autowired
    RedeemCouponUseCase redeemCoupon;

    @Autowired
    ApplicationEvents events;

    @Test
    void redeemingACouponPublishesCouponRedeemed() {
        var id = …; // create a coupon through the module's use cases or its repository port

        redeemCoupon.redeem(new RedeemCouponCommand(id));

        assertThat(events.stream(CouponRedeemed.class)).singleElement()
                .extracting(CouponRedeemed::couponId).isEqualTo(id.value());
    }
}
```

`RecordApplicationEvents` and `ApplicationEvents` are in
`org.springframework.test.context.event`. Write the set-up line out in
full.

### An integration event from a module

Follow the section of the module's base with `<base package>.<module>`
in place of `<base package>`, and:

- `Outbox`, `EventEnvelope` and `Destinations` are the shared ones in
  `<base package>.shared.messaging` (the outbox in its `outbox`
  sub-package). `Destinations` lists the destinations of every module.
- The event type carries the module:
  `<base package>.<module>.<event-name>.v<major>`, or the project's own
  format with the module's package as `{base-package}`.
- The topic bean goes in the shared `MessagingConfiguration`; its `@Bean`
  method name must be unique in the project.

## 6. Tests of an integration event

**That it is handed over**: the assertions added in the base section.

**That it leaves, in the envelope.** One integration test per aggregate,
`<Aggregate>EventsPublishingIntegrationTest`, in the base package of the
test sources (the module's test package in a `modular-monolith`). It
performs the operation through its use case or service (in
`vertical-slice`, through the entry point of the feature, or its handler
while it has none; for the handler, as for a job, that means a class of
its own: section 4) and reads the broker. The
listing is the `hexagonal` one; sections 3 and 4 give what differs on the
other bases. If the test exists, add a test method, or extend the flow
when the new event follows another one of the same aggregate.

For Kafka:

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CouponEventsPublishingIntegrationTest {

    @Autowired
    RedeemCouponUseCase redeemCoupon;

    @Autowired
    CouponRepository coupons;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JsonMapper json;

    @Test
    void publishesCouponRedeemedInTheEnvelope() {
        var now = Instant.now();
        var coupon = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), now.plus(Duration.ofDays(7)), now);
        coupons.save(coupon);

        try (var consumer = consumers.createConsumer("coupon-events-test", null, null, fromTheStart())) {
            consumer.subscribe(List.of(Destinations.COUPON_EVENTS));
            redeemCoupon.redeem(new RedeemCouponCommand(coupon.id()));

            var received = new ArrayList<EventEnvelope>();
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (record.key().equals(coupon.id().value().toString())) {
                        received.add(json.readValue(record.value(), EventEnvelope.class));
                    }
                }
                assertThat(received).extracting(EventEnvelope::type)
                        .containsExactly("com.acme.coupons.coupon-redeemed.v1");
            });

            var redeemed = received.getFirst();
            assertThat(redeemed.specversion()).isEqualTo("1.0");
            assertThat(redeemed.source()).isEqualTo("/coupons-service");
            assertThat(redeemed.subject()).isEqualTo(coupon.id().value().toString());
            assertThat(redeemed.data().get("percentOff").asInt()).isEqualTo(10);
        }
    }

    private static Properties fromTheStart() {
        var properties = new Properties();
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return properties;
    }
}
```

- `ConsumerFactory` is `org.springframework.kafka.core.ConsumerFactory`,
  `ConsumerConfig` and `ConsumerRecord` are in
  `org.apache.kafka.clients.consumer`, `Properties` is `java.util.Properties`,
  `await` is `org.awaitility.Awaitility.await`, and `JsonMapper` is
  `tools.jackson.databind.json.JsonMapper`.
- Use a consumer group name no other test uses.
- Set the state up through the repository port when the aggregate can be
  built on its own, and through the use cases that create it otherwise.
- `data()` is a Jackson `JsonNode`: read fields with `asString()`,
  `asInt()` or `asLong()`.
- Filtering by key keeps the test independent of what other tests wrote
  to the topic.
- The offset is set on the consumer: a property on `@SpringBootTest`
  would start one more application context, with its own broker. A
  test that exists and has that property keeps it, unless the user wants
  it changed.
- Do not create `src/test/resources/application.yaml`: it would replace
  the main one in every test.

For RabbitMQ, sections 3 and 4 have the whole test for their bases. In
short: declare in the test a queue bound to the exchange with `#`
through an `AmqpAdmin`, perform the operation, then read with
`RabbitTemplate.receive(queue, timeout)` and assert the routing key (the
event type), the content type and the envelope. Declare the queue as
`new Queue(name)` (durable, not exclusive, not auto-delete): RabbitMQ 4
refuses transient non-exclusive queues, and an auto-delete queue
disappears after the first `receive`.

## 7. Build

```bash
./mvnw -B verify
```

With several events in one run, this build runs once, after the last.
After each one, run its tests and the architecture tests, for example
`./mvnw -B test -Dtest='Coupon*Test,RedeemCoupon*Test,ArchitectureTest'`.

Expected: the build passes and its output has no line containing `WARN`
that was not there before; the unit tests, the publishing test and
`ArchitectureTest` pass.

- "The switch expression does not cover all possible input values": a
  domain event was added to the sealed interface and not mapped in the
  adapter.
- An unsatisfied dependency on the event port when the context starts:
  the adapter is missing, or a use case bean was not given the port.
- The publishing test times out with nothing received: check that the
  use case, service or handler hands the event over, and that the
  destination constant is the one the test subscribes to.
- "No qualifying bean of type '…Events'" in a `@DataJpaTest` of a
  service or handler: the test does not declare the publisher as a
  `@MockitoBean`.
- "Argument(s) are different" with two objects that print the same: the
  handler handed over another instance of the model object than the
  test holds. Match it with `assertArg`, as section 4 shows.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
