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
| `layered` | No separate type | The service, calling a publisher component | `<Aggregate>Events` in `messaging.outbox` |
| `vertical-slice` | No separate type | The handler, calling a publisher component | `<Aggregate>Events` in the feature or in `shared.<concept>` |
| `modular-monolith` | As the module's base says | As the module's base says | As the module's base says, with the shared outbox |

Section 5 covers the other audience of a `modular-monolith`: events for
the other modules.

Built: the first and the second event of an aggregate in `hexagonal`
with Kafka; a public module event from a hexagonal module.

**Not built yet:** sections 3 (`layered`) and 4 (`vertical-slice`);
RabbitMQ on any base; an integration event published from a module; a
second version of a published event.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

Then read: the aggregate and the operation that produces the event, any
event of the same aggregate that already exists and, for an event that
goes to other services, the classes the add-on created (`EventEnvelope`,
`Destinations`, `Outbox`), `MessagingConfiguration` and
`src/main/resources/asyncapi.yaml`. A second event follows
the first one's shape exactly.

## 1. Conventions for every base

**Listings.** The listings below leave out the imports of the project's
own classes; add them. Where the project already has an event, match its
style in what the listings leave open.

**Names**, from [java/messaging.md](java/messaging.md), for an event
`CouponRedeemed` of `coupons-service` with base package
`com.acme.coupons`:

| What | Value |
|---|---|
| Payload record | `CouponRedeemedV1` |
| Event type | `com.acme.coupons.coupon-redeemed.v1` |
| Source | `/coupons-service` |
| Subject | The id of the aggregate, as a string |
| Kafka topic (constant in `Destinations`) | `coupons.coupon-events`, as `COUPON_EVENTS`: one topic per aggregate |
| RabbitMQ exchange (constant in `Destinations`) | `coupons.events`: one exchange for the service, under the constant that is already there, or `EVENTS` if there is none; the routing key is the event type |

**Payload.** A record of JDK types only: `UUID`, `String`, numbers,
`boolean`, `Instant`, lists and nested records. It carries the id of the
aggregate, when it happened, and what a receiver cannot know otherwise.
Enums of the model travel as their name in a `String`. Its static `from`
factory, shown in the base section, copies from the model:

```java
/**
 * Payload of {@code coupon-redeemed.v1}: a coupon was redeemed.
 */
record CouponRedeemedV1(UUID couponId, String code, int percentOff, Instant redeemedAt) {
}
```

**The first event of an aggregate** also needs a destination. Do these
only if they are missing:

- With Kafka, a constant in `Destinations` and a topic bean in
  `MessagingConfiguration`:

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
- With RabbitMQ, the service's exchange is shared by all its events. If
  `Destinations` has no exchange constant yet, add it with its bean:

  ```java
  @Bean
  TopicExchange eventsExchange() {
      return new TopicExchange(Destinations.EVENTS, true, false);
  }
  ```

  `TopicExchange` is `org.springframework.amqp.core.TopicExchange`.

**A new version of a published event** is a new payload record
(`CouponRedeemedV2`) with a new type string (`….coupon-redeemed.v2`),
published next to `V1` from the same fact until the user says the old one
can go. Never edit `V1`.

**Contract document.** In `src/main/resources/asyncapi.yaml`, following
the document that is there and
[java/messaging.md](java/messaging.md): the message under
`components.messages`, its payload schema under `components.schemas`
with exactly the fields of the record, a reference to the message in the
channel of its destination, and a reference in the `send` operation of
that channel. If the channel does not exist (first event of the
aggregate with Kafka), add the channel and its `send` operation. If a
shared part of the document describes only the aggregate that published
so far (an envelope `subject` described as "the order id"), reword it
to cover the new one.

**When it happened.** The time of the event is the time the operation
ran. If the operation does not receive one yet, give the aggregate's
method an `Instant now` parameter and have the use case, service or
handler pass `clock.instant()` from a `java.time.Clock` it takes in its
constructor (see `use-case-wiring.md` for the bean); fix the callers
and tests that stop compiling. Do not add a field or a column for it
unless the user wants the time stored.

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
case tests alike (the object saved in the fake repository still holds
it). Wherever such a test asserts on events, call `pullEvents()` on the
object once after setting it up.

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

**First event of the aggregate.** Create the port, and for **every** use
case that saves this aggregate (not only the one that produces the new
event: any operation may record events later):

- add the port to the constructor and the two lines above;
- add the parameter to its bean method in `UseCaseConfiguration`
  (see [java/use-case-wiring.md](java/use-case-wiring.md));
- add a recording fake to its test, and assert what was handed over
  where the use case produces an event.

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

If the port exists, only the use case that produces the new event gains
an assertion.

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

## 3. Base `layered`

There is no separate domain event: the service that performs the
operation says what happened to a publisher component, inside its
`@Transactional` method.

| Piece | Package |
|---|---|
| `<Aggregate>Events` and the payload records | `<base package>.messaging.outbox` |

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

    public CouponEvents(Outbox outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    public void redeemed(Coupon coupon, Instant now) {
        outbox.append(Destinations.COUPON_EVENTS, EventEnvelope.of(SOURCE, TYPE_PREFIX + "coupon-redeemed.v1",
                coupon.getId().toString(), now, json.valueToTree(CouponRedeemedV1.from(coupon))));
    }
}
```

One method per event, named with the past participle. The payload's
factory copies from the model object
(`static CouponRedeemedV1 from(Coupon coupon)`). If the component
exists, add the method.

In the service, after the model method succeeded:

```java
@Transactional
public Coupon redeem(UUID id) {
    var coupon = get(id);
    coupon.redeem(clock.instant());
    events.redeemed(coupon, clock.instant());
    return coupon;
}
```

Add the component to the service's constructor (show the diff). The
service test of `generate-use-case` runs against the database with
`@DataJpaTest`, which does not load the outbox: declare the publisher
there as a `@MockitoBean` and verify the call
(`then(events).should().redeemed(any(), any())`).

## 4. Base `vertical-slice`

As `layered`, with the handler in the place of the service:

| Where the publisher and its payloads go | When |
|---|---|
| `<base package>.features.<feature>`, package-private | Only this feature publishes events of that model class |
| `<base package>.shared.<concept>`, public | A second feature publishes events of the same model class: move it there and show the move |

The handler calls it inside its `@Transactional` method, after the model
method succeeded. In the handler's `@DataJpaTest`, declare the publisher
as a `@MockitoBean` and verify the call.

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
so an incompatible change breaks the build instead of a consumer.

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
after saving; the port is added to its constructor, to its bean method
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
its transaction.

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
  `<base package>.<module>.<event-name>.v<major>`.
- The topic bean goes in the shared `MessagingConfiguration`; its `@Bean`
  method name must be unique in the project.

## 6. Tests of an integration event

**That it is handed over**: the assertions added in the base section.

**That it leaves, in the envelope.** One integration test per aggregate,
`<Aggregate>EventsPublishingIntegrationTest`, in the base package of the
test sources (the module's test package in a `modular-monolith`). It
performs the operation through its use case, service or handler and
reads the broker. If the test exists, add a test method, or extend the
flow when the new event follows another one of the same aggregate.

For Kafka:

```java
@SpringBootTest(properties = "spring.kafka.consumer.auto-offset-reset=earliest")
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

        try (var consumer = consumers.createConsumer("coupon-events-test", null)) {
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
}
```

- `ConsumerFactory` is `org.springframework.kafka.core.ConsumerFactory`,
  `ConsumerRecord` is `org.apache.kafka.clients.consumer.ConsumerRecord`,
  `await` is `org.awaitility.Awaitility.await`, and `JsonMapper` is
  `tools.jackson.databind.json.JsonMapper`.
- Use a consumer group name no other test uses.
- Set the state up through the repository port when the aggregate can be
  built on its own, and through the use cases that create it otherwise.
- `data()` is a Jackson `JsonNode`: read fields with `asString()`,
  `asInt()` or `asLong()`.
- Filtering by key keeps the test independent of what other tests wrote
  to the topic.
- Do not create `src/test/resources/application.yaml`: it would replace
  the main one in every test.

For RabbitMQ, declare in the test a queue bound to the exchange with `#`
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

Expected: the build passes and its output has no line containing `WARN`
that was not there before; the unit tests, the publishing test and
`ArchitectureTest` pass.

- "The switch expression does not cover all possible input values": a
  domain event was added to the sealed interface and not mapped in the
  adapter.
- An unsatisfied dependency on the event port when the context starts:
  the adapter is missing, or a use case bean was not given the port.
- The publishing test times out with nothing received: check that the
  use case hands the events over after saving, and that the destination
  constant is the one the test subscribes to.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
