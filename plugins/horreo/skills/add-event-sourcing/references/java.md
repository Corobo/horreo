# Event sourcing for Java projects

An append-only event store in PostgreSQL written with `JdbcClient`,
aggregates rebuilt from their events behind the existing repository
port, and a current-state view kept by a projector in the same
transaction. Package layouts are in [java/layouts.md](java/layouts.md);
migration rules in [java/migrations.md](java/migrations.md). The design
is in horreo's ADR 0019.

`<base package>` is `project.base-package` from the manifest and
`<base package path>` the same with `/` instead of `.`. Package roles
(`<domain>`, `<outbound adapters>`, `<inbound adapters>`) are the names
of the manifest's `naming` in the table of
[java/layouts.md](java/layouts.md). The listings convert an `Order` that
is placed with lines and can be cancelled; its events are `OrderPlaced`
and `OrderCancelled`, under a sealed `OrderEvent`.

| Base | Supported |
|---|---|
| `hexagonal` | Yes: the section below |
| `layered`, `vertical-slice`, `modular-monolith` | No. The catalog refuses them |

Built: the `hexagonal` base with `ports-and-adapters`, converting the
`Order` of a copy of `java-hexagonal-orders` (cqrs, persistence,
rest-api, a Kafka publisher with outbox, scheduled jobs) and, by an
agent following this skill cold, the `Shipment` of a copy of
`java-hexagonal-shipping` (no events before, no publisher, no REST
API, only a `findByOrderId` finder). Both builds pass with no new
warnings. Neither is an example of the repository. An agent following
the skills cold also built a new project up to an event-sourced
`Checkout` (cqrs, persistence, rest-api, Kafka publisher and consumer,
and a saga on top); that project is an example and CI builds it.

**Not built yet:** the `clean` and `onion` namings; an aggregate whose
id is not a UUID; the text below for a project without
`messaging-publisher` was written after the cold run; snapshots; upcasting of old event versions; projections that read the
whole store asynchronously; importing rows that already exist.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

**Listings.** They use the package names of `ports-and-adapters`
(`infrastructure.adapter.out`, `domain`); with another naming use the
packages of the same roles. They leave out the imports of the project's
own classes (`Order`, `OrderEvent`, `OrderRepository` and so on); add
them. `DatabaseConfiguration` is in the base package of the test sources;
if the project does not have it, the `@DataJpaTest` imports
`TestcontainersConfiguration`, from the same package, like its other
tests. Where the project already has code of the same kind, its habits
win over the listings in everything that is not a rule of this reference.

**Jackson.** The codec uses Jackson 3 (`tools.jackson.databind`). It
comes with the web starter (the `rest-api` add-on). If the project has
no `spring-boot-starter-webmvc`, add this to `pom.xml` (show the diff):

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-jackson</artifactId>
</dependency>
```

Nothing else is added: `JdbcClient` comes with the JPA starter of the
`persistence` add-on.

## 1. The event store table

Once per project. Create the next migration (list the folder for the
number), for example `V4__create_stored_event.sql`:

```sql
create table stored_event (
    position    bigint                   generated always as identity primary key,
    stream_type varchar(64)              not null,
    stream_id   varchar(255)             not null,
    version     bigint                   not null check (version > 0),
    type        varchar(255)             not null,
    payload     jsonb                    not null,
    occurred_at timestamp with time zone not null,
    stored_at   timestamp with time zone not null,
    unique (stream_type, stream_id, version)
);
```

- A **stream** is one aggregate instance: `stream_type` is the
  aggregate's name (`Order`) and `stream_id` its id as text.
- `version` numbers the events of a stream from 1. The unique constraint
  is the optimistic lock: two transactions that loaded the same version
  cannot both append the next one.
- `position` orders every event of the store. Nothing reads it yet; it
  is there for a later reader of the whole store.
- Rows are never updated or deleted.

## 2. The event store classes

Once per project, in `<outbound adapters>.eventstore`. Create
`package-info.java`:

```java
/**
 * Event store: the append-only history of the event-sourced aggregates, one stream per aggregate instance.
 *
 * <p>Used only by the outbound adapters that store those aggregates.
 */
package <base package>.infrastructure.adapter.out.eventstore;
```

`StoredEvent.java`:

```java
package <base package>.infrastructure.adapter.out.eventstore;

import java.time.Instant;
import java.util.Objects;

/**
 * One event as the store keeps it: its type name, its JSON payload and when it happened.
 */
public record StoredEvent(String type, String payload, Instant occurredAt) {

    public StoredEvent {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
```

`EventStore.java`:

```java
package <base package>.infrastructure.adapter.out.eventstore;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Appends events to a stream and reads a stream back. Events are never changed or deleted.
 *
 * <p>A stream is one aggregate instance, named by its type and its id. Appending says which version the stream must
 * still have; if another transaction appended first, the append fails with an {@link OptimisticLockingFailureException}
 * and nothing is stored.
 */
@Component
public class EventStore {

    private final JdbcClient jdbc;

    EventStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String streamType, String streamId, long expectedVersion, List<StoredEvent> events) {
        var version = expectedVersion;
        try {
            for (var event : events) {
                version++;
                jdbc.sql("""
                        insert into stored_event (stream_type, stream_id, version, type, payload, occurred_at, stored_at)
                        values (:streamType, :streamId, :version, :type, cast(:payload as jsonb), :occurredAt, :storedAt)
                        """)
                        .param("streamType", streamType)
                        .param("streamId", streamId)
                        .param("version", version)
                        .param("type", event.type())
                        .param("payload", event.payload())
                        .param("occurredAt", Timestamp.from(event.occurredAt()))
                        .param("storedAt", Timestamp.from(Instant.now()))
                        .update();
            }
        } catch (DuplicateKeyException conflict) {
            throw new OptimisticLockingFailureException("%s %s was changed by another transaction after version %d"
                    .formatted(streamType, streamId, expectedVersion), conflict);
        }
    }

    public List<StoredEvent> load(String streamType, String streamId) {
        return jdbc.sql("""
                select type, payload, occurred_at from stored_event
                where stream_type = :streamType and stream_id = :streamId
                order by version
                """)
                .param("streamType", streamType)
                .param("streamId", streamId)
                .query((row, number) -> new StoredEvent(row.getString("type"), row.getString("payload"),
                        row.getTimestamp("occurred_at").toInstant()))
                .list();
    }
}
```

- `append` joins the use case's transaction (`MANDATORY`): the events,
  the view and the outbox rows are committed together or not at all.
- Instants go to the driver as `java.sql.Timestamp`: the PostgreSQL
  driver does not accept `Instant` as a `JdbcClient` parameter.
- A unique violation on PostgreSQL aborts the transaction, so the
  conflict cannot be retried inside it. The caller retries the whole
  use case, or the user does (the `409` below).

## 3. Base `hexagonal`

Steps 3.1 to 3.6 are repeated for each aggregate the user chose. The
domain changes; the ports, the use cases and the query side do not.

### 3.1 The aggregate is the fold of its events

Rewrite the aggregate root (show the diff). The rules:

- **Every change of state is an event**, recorded through one private
  `record` method. The creation factory checks its rules and records the
  creation event; each operation checks its rules against the current
  state and records its event. No method assigns a field directly.
- **One private `apply` method sets the state from an event**, with a
  `switch` over the sealed event interface, so a new event that is not
  applied fails to compile. `record` and `restore` both go through it.
- **The creation event carries everything the aggregate needs to
  exist**; later events carry what they change. A value that readers of
  the history need but that is computed (a total) is computed before
  recording and carried in the event; the aggregate may still compute it
  from its own state.
- An event may carry facts that set no field of the aggregate (the
  reason of a cancellation): history keeps them.
- The state fields are no longer `final` (they are set by `apply`); the
  two lists of events stay `final`. The constructor is private with no
  arguments.
- `restore(history)` replaces the `restore` that took stored state. It
  checks only that the history starts with the creation event; no other
  rule runs again.
- The other checks keep the exception they raise today:
  `InvalidValueException` in a project that has it. The listing is of a
  project that uses `IllegalArgumentException`.
- Two lists: **unsaved** events, read by the repository through
  `unsavedEvents()` and cleared by `markSaved()`, which also advances
  `version()`; and **unpublished** events, pulled by the use case with
  `pullEvents()` as before.
- **Without the `messaging-publisher` add-on** nothing pulls events:
  leave out the `unpublished` list and `pullEvents()`, and record into
  `unsaved` only. When events are published later, add both as in the
  listing below: the generators do not know event-sourced aggregates.

```java
package <base package>.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Aggregate root: an order placed by a customer. Event sourced: its state is the result of applying its events in
 * order, and every change is recorded as a new event.
 */
public final class Order {

    private OrderId id;
    private CustomerId customerId;
    private List<OrderLine> lines;
    private Instant placedAt;
    private OrderStatus status;
    private long version;
    private final List<OrderEvent> unsaved = new ArrayList<>();
    private final List<OrderEvent> unpublished = new ArrayList<>();

    private Order() {
    }

    /**
     * Places a new order. It records an {@link OrderPlaced} event.
     */
    public static Order place(OrderId id, CustomerId customerId, List<OrderLine> lines, Instant now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(now, "now");
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("An order needs at least one line");
        }
        var order = new Order();
        var copy = List.copyOf(lines);
        order.record(new OrderPlaced(id, customerId, copy, totalCents(copy), now));
        return order;
    }

    /**
     * Rebuilds an order from its stored history, oldest event first. No rule is checked again and no event is
     * recorded. Only the repository calls it.
     */
    public static Order restore(List<OrderEvent> history) {
        if (history.isEmpty() || !(history.getFirst() instanceof OrderPlaced)) {
            throw new IllegalArgumentException("The history of an order starts with OrderPlaced");
        }
        var order = new Order();
        history.forEach(order::apply);
        order.version = history.size();
        return order;
    }

    public void cancel(CancellationReason reason, Instant now) {
        if (status == OrderStatus.CANCELLED) {
            throw new OrderAlreadyCancelledException(id);
        }
        record(new OrderCancelled(id, reason, now));
    }

    /**
     * Returns the events recorded since the last call and forgets them, for publication.
     */
    public List<OrderEvent> pullEvents() {
        var pulled = List.copyOf(unpublished);
        unpublished.clear();
        return pulled;
    }

    /**
     * Number of events already stored: the version the store must still have when the new events are appended.
     */
    public long version() {
        return version;
    }

    /**
     * Events recorded since the order was loaded or last saved, oldest first. Only the repository calls it.
     */
    public List<OrderEvent> unsavedEvents() {
        return List.copyOf(unsaved);
    }

    /**
     * Tells the order that its unsaved events are stored. Only the repository calls it.
     */
    public void markSaved() {
        version += unsaved.size();
        unsaved.clear();
    }

    private void record(OrderEvent event) {
        apply(event);
        unsaved.add(event);
        unpublished.add(event);
    }

    private void apply(OrderEvent event) {
        switch (event) {
            case OrderPlaced placed -> {
                id = placed.orderId();
                customerId = placed.customerId();
                lines = placed.lines();
                placedAt = placed.occurredAt();
                status = OrderStatus.PENDING;
            }
            case OrderCancelled cancelled -> status = OrderStatus.CANCELLED;
        }
    }

    private static long totalCents(List<OrderLine> lines) {
        return lines.stream().mapToLong(OrderLine::totalCents).reduce(0, Math::addExact);
    }

    public long totalCents() {
        return totalCents(lines);
    }

    // Keep the other queries of the aggregate (paymentWindowExpired, the getters) as they were.
}
```

The last comment stands for code the aggregate already has; do not copy
it.

If the aggregate had no events yet, create in the domain package a
sealed interface named after the aggregate and one record per agreed
event. The interface declares the aggregate's id, with the accessor
named as in the events, and `occurredAt()`:

```java
/**
 * Something that happened to a shipment, recorded by the aggregate.
 */
public sealed interface ShipmentEvent permits ShipmentPrepared {

    ShipmentId shipmentId();

    Instant occurredAt();
}
```

```java
/**
 * A shipment started being prepared for an order.
 */
public record ShipmentPrepared(ShipmentId shipmentId, OrderId orderId, Instant occurredAt) implements ShipmentEvent {
}
```

Event records use domain types and validate nothing: they are facts
already checked by the aggregate when it recorded them.

### 3.2 The codec

Next to the persistence adapter, in `<outbound adapters>.persistence`,
create `<Aggregate>EventCodec.java`:

```java
package <base package>.infrastructure.adapter.out.persistence;

import <base package>.infrastructure.adapter.out.eventstore.StoredEvent;
import tools.jackson.databind.json.JsonMapper;

/**
 * Turns order events into stored events and back. The type names and the JSON shape are a contract with every event
 * already stored: change them only in compatible ways, and pin them in {@code OrderEventCodecTest}.
 *
 * <p>It owns its JSON mapper, so that the application's Jackson settings cannot change how history is read.
 */
final class OrderEventCodec {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private OrderEventCodec() {
    }

    static StoredEvent encode(OrderEvent event) {
        var type = switch (event) {
            case OrderPlaced placed -> "OrderPlaced";
            case OrderCancelled cancelled -> "OrderCancelled";
        };
        return new StoredEvent(type, JSON.writeValueAsString(event), event.occurredAt());
    }

    static OrderEvent decode(StoredEvent stored) {
        var type = switch (stored.type()) {
            case "OrderPlaced" -> OrderPlaced.class;
            case "OrderCancelled" -> OrderCancelled.class;
            default -> throw new IllegalStateException("Unknown order event type " + stored.type());
        };
        return JSON.readValue(stored.payload(), type);
    }
}
```

- The type name is written out, not taken from the class name, so a
  class can be renamed without changing stored history.
- Jackson reads records through their canonical constructor, so the
  validation of each value object runs again on read. A value object
  whose rule became stricter can make old events unreadable: the
  contract test (3.6) shows it.

### 3.3 The projector

The table the aggregate was stored in stays, as its **current-state
view**, with its JPA entity. Create `<Aggregate>Projector.java` in the
same package; it updates the view from the events just appended, in the
same transaction:

```java
package <base package>.infrastructure.adapter.out.persistence;

import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Keeps the current state of each order in its table, from the events just appended and in the same transaction. The
 * table serves the queries and the finders; the event store stays the source of truth.
 */
@Component
class OrderProjector {

    private final OrderJpaRepository orders;

    OrderProjector(OrderJpaRepository orders) {
        this.orders = orders;
    }

    void project(List<OrderEvent> events) {
        for (var event : events) {
            switch (event) {
                case OrderPlaced placed -> {
                    var entity = new OrderEntity();
                    entity.setId(placed.orderId().value());
                    entity.setCustomerId(placed.customerId().value());
                    entity.setStatus(OrderStatus.PENDING);
                    entity.setTotalCents(placed.totalCents());
                    entity.setPlacedAt(placed.occurredAt());
                    entity.replaceLines(placed.lines().stream()
                            .map(line -> new OrderLineEmbeddable(line.sku(), line.quantity(), line.unitPriceCents()))
                            .toList());
                    orders.save(entity);
                }
                case OrderCancelled cancelled -> orders.findById(cancelled.orderId().value())
                        .orElseThrow(() -> new IllegalStateException("No view for order " + cancelled.orderId()))
                        .setStatus(OrderStatus.CANCELLED);
            }
        }
    }
}
```

Change only the documentation comment of the entity, to say it is the
view kept by the projector (show the diff). The code of the adapter of
the read port (`OrderViewsAdapter` in the example) does not change;
update its comment if it says it reads the stored state.

An event that changes an existing row loads the entity and changes it:
inside the transaction JPA writes the change at commit, so no `save` is
needed.

### 3.4 The repository adapter

Replace the state-stored adapter (`OrderPersistenceAdapter`) with
`<Aggregate>EventSourcedRepository.java`, implementing the same port.
Delete the old class (show it in the diff):

```java
package <base package>.infrastructure.adapter.out.persistence;

import <base package>.infrastructure.adapter.out.eventstore.EventStore;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Stores order aggregates as their events. Saving appends the new events to the order's stream and updates its view;
 * loading replays the stream.
 */
@Component
class OrderEventSourcedRepository implements OrderRepository {

    private static final String STREAM_TYPE = "Order";

    private final EventStore store;
    private final OrderProjector projector;
    private final OrderJpaRepository views;

    OrderEventSourcedRepository(EventStore store, OrderProjector projector, OrderJpaRepository views) {
        this.store = store;
        this.projector = projector;
        this.views = views;
    }

    @Override
    public void save(Order order) {
        var events = order.unsavedEvents();
        if (events.isEmpty()) {
            return;
        }
        store.append(STREAM_TYPE, order.id().value().toString(), order.version(),
                events.stream().map(OrderEventCodec::encode).toList());
        projector.project(events);
        order.markSaved();
    }

    @Override
    public Optional<Order> findById(OrderId id) {
        var history = store.load(STREAM_TYPE, id.value().toString());
        if (history.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(Order.restore(history.stream().map(OrderEventCodec::decode).toList()));
    }

    @Override
    public List<Order> findPendingPlacedUpTo(Instant placedAt) {
        return views.findByStatusAndPlacedAtLessThanEqual(OrderStatus.PENDING, placedAt).stream()
                .map(view -> findById(new OrderId(view.getId())).orElseThrow())
                .toList();
    }
}
```

- `STREAM_TYPE` is the aggregate's name. It is stored in every row:
  never change it.
- **Finders** read the ids from the view and load each aggregate from
  its stream. Keep the Spring Data query methods of the old adapter that
  finders use. If the port has no `findById` (only finders such as
  `findByOrderId`), keep the loading as a private method. A view row
  whose stream is empty is a bug: throw `IllegalStateException`.
- The fake repository of the use case tests (`InMemoryOrderRepository`)
  does not change, unless it makes copies with the old `restore`: then it
  keeps the instance it is given, and a test that relied on the copy is
  adapted.

### 3.5 A version conflict over HTTP

Only with the `rest-api` add-on. If a method already maps
`OptimisticLockingFailureException`, add nothing: two for one exception
stop the application. Otherwise add to the existing
`ProblemDetailsHandler` of the REST adapter (show the diff):

```java
@ExceptionHandler(OptimisticLockingFailureException.class)
ProblemDetail concurrentChange(OptimisticLockingFailureException exception) {
    var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
            "Another request changed it at the same moment; read it again before you retry");
    problem.setTitle("Changed at the same moment");
    return problem;
}
```

with `import org.springframework.dao.OptimisticLockingFailureException;`.
The client reloads and tries again.

### 3.6 Tests

**Domain test** (`<Aggregate>Test`, existing). The first test below
replaces the test of the old `restore` (add it if there was none); add
the other two. The other tests do not change. With a single kind of
event, the invalid history is the empty list:

```java
@Test
void restoringReplaysTheHistoryWithoutRecordingEvents() {
    var id = OrderId.newId();
    var order = Order.restore(List.of(new OrderPlaced(id, CUSTOMER, LINES, 2850, NOW),
            new OrderCancelled(id, CancellationReason.CUSTOMER_REQUEST, NOW)));

    assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
    assertThat(order.placedAt()).isEqualTo(NOW);
    assertThat(order.version()).isEqualTo(2);
    assertThat(order.unsavedEvents()).isEmpty();
    assertThat(order.pullEvents()).isEmpty();
}

@Test
void aHistoryStartsWithThePlacement() {
    assertThatIllegalArgumentException().isThrownBy(() -> Order.restore(
            List.of(new OrderCancelled(OrderId.newId(), CancellationReason.CUSTOMER_REQUEST, NOW))));
}

@Test
void savingForgetsTheUnsavedEventsButNotTheOnesToPublish() {
    var order = Order.place(OrderId.newId(), CUSTOMER, LINES, NOW);
    order.cancel(CancellationReason.CUSTOMER_REQUEST, NOW);

    assertThat(order.unsavedEvents()).hasSize(2);
    order.markSaved();

    assertThat(order.version()).isEqualTo(2);
    assertThat(order.unsavedEvents()).isEmpty();
    assertThat(order.pullEvents()).hasSize(2);
}
```

**Codec contract test**, `<Aggregate>EventCodecTest.java` next to the
codec in the test sources. It pins the stored JSON of **every** event,
written by hand, with fixed ids and instants, in both directions:
writing must produce it exactly (Jackson ignores unknown fields when
reading, so a test that only reads would miss a field added by
mistake), and reading it must give the event back:

```java
package <base package>.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import <base package>.infrastructure.adapter.out.eventstore.StoredEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Pins the stored form of each order event. A failure here means events already stored could no longer be read.
 */
class OrderEventCodecTest {

    private static final OrderId ORDER = new OrderId(UUID.fromString("6b1f0a9e-4c3d-4e5f-8a7b-1c2d3e4f5a6b"));
    private static final CustomerId CUSTOMER = new CustomerId(UUID.fromString("0f9e8d7c-6b5a-4c3d-9e2f-1a0b9c8d7e6f"));
    private static final Instant AT = Instant.parse("2026-11-26T10:00:00Z");

    private static final String PLACED_JSON = """
            {"orderId":{"value":"6b1f0a9e-4c3d-4e5f-8a7b-1c2d3e4f5a6b"},\
            "customerId":{"value":"0f9e8d7c-6b5a-4c3d-9e2f-1a0b9c8d7e6f"},\
            "lines":[{"sku":"MUG-1","quantity":2,"unitPriceCents":1200}],\
            "totalCents":2400,"occurredAt":"2026-11-26T10:00:00Z"}""";
    private static final String CANCELLED_JSON = """
            {"orderId":{"value":"6b1f0a9e-4c3d-4e5f-8a7b-1c2d3e4f5a6b"},\
            "reason":"CUSTOMER_REQUEST","occurredAt":"2026-11-26T10:00:00Z"}""";

    @Test
    void orderPlacedHasAStableStoredForm() {
        var event = new OrderPlaced(ORDER, CUSTOMER, List.of(new OrderLine("MUG-1", 2, 1200)), 2400, AT);

        assertThat(OrderEventCodec.encode(event)).isEqualTo(new StoredEvent("OrderPlaced", PLACED_JSON, AT));
        assertThat(OrderEventCodec.decode(new StoredEvent("OrderPlaced", PLACED_JSON, AT))).isEqualTo(event);
    }

    @Test
    void orderCancelledHasAStableStoredForm() {
        var event = new OrderCancelled(ORDER, CancellationReason.CUSTOMER_REQUEST, AT);

        assertThat(OrderEventCodec.encode(event)).isEqualTo(new StoredEvent("OrderCancelled", CANCELLED_JSON, AT));
        assertThat(OrderEventCodec.decode(new StoredEvent("OrderCancelled", CANCELLED_JSON, AT))).isEqualTo(event);
    }
}
```

The JSON has no spaces and lists the record components in declaration
order. Write it from the event's record components: a value object
record is an object with its components (`{"value":"…"}`), an enum its
name, an `Instant` an ISO-8601 string. If a pinned JSON does not read,
fix the JSON in the test only after checking that nothing was stored in
the old shape.

**Repository test.** Rename the existing adapter test to
`<Aggregate>EventSourcedRepositoryTest` and import the new classes
instead of the old adapter:

```java
@DataJpaTest
@Import({DatabaseConfiguration.class, EventStore.class, OrderEventSourcedRepository.class, OrderProjector.class,
        OrderViewsAdapter.class})
class OrderEventSourcedRepositoryTest {
```

Keep its tests of the round trip, the finders and the views. If one
commits a change over a stale aggregate, keep it too and delete its
events in the same `finally`: `delete from stored_event where stream_id =
:id`, with the id as text. The `@Version` of the entity stays; it is now
the version of the view. In a
recursive comparison of a loaded aggregate with the saved one, ignore
`unpublished` (the saved instance still holds the events to publish).
Replace a test that saved twice to check an update with one that also
checks the stream, and add the conflict and the empty stream. They need
`assertThatThrownBy` (AssertJ), `org.springframework.dao.OptimisticLockingFailureException`
and `org.springframework.jdbc.core.simple.JdbcClient`. Instants in
these tests are truncated to microseconds (`Instant.now().truncatedTo(ChronoUnit.MICROS)`),
the precision PostgreSQL keeps:

```java
@Autowired
JdbcClient jdbc;

@Test
void savingAgainAppendsOnlyTheNewEvents() {
    var order = newOrder(NOW);
    orders.save(order);
    entityManager.flush();
    entityManager.clear();

    order.cancel(CancellationReason.CUSTOMER_REQUEST, NOW);
    orders.save(order);
    entityManager.flush();
    entityManager.clear();

    assertThat(orders.findById(order.id())).get().satisfies(stored -> {
        assertThat(stored.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(stored.version()).isEqualTo(2);
    });
    assertThat(jdbc.sql("select type from stored_event where stream_id = :id order by version")
            .param("id", order.id().value().toString()).query(String.class).list())
            .containsExactly("OrderPlaced", "OrderCancelled");
}

@Test
void refusesToAppendToAStreamThatChangedSinceItWasLoaded() {
    var order = newOrder(NOW);
    orders.save(order);
    var first = orders.findById(order.id()).orElseThrow();
    var second = orders.findById(order.id()).orElseThrow();

    first.cancel(CancellationReason.CUSTOMER_REQUEST, NOW);
    orders.save(first);
    second.cancel(CancellationReason.PAYMENT_WINDOW_EXPIRED, NOW);

    assertThatThrownBy(() -> orders.save(second)).isInstanceOf(OptimisticLockingFailureException.class);
}

@Test
void anOrderWithNoEventsIsNotFound() {
    assertThat(orders.findById(OrderId.newId())).isEmpty();
}
```

The conflict must be the last statement of its test: after the unique
violation PostgreSQL refuses every other statement of the transaction.

`entityManager` is a `TestEntityManager`
(`org.springframework.boot.jpa.test.autoconfigure.TestEntityManager`)
injected with `@Autowired`. The events are written with `JdbcClient`
at once, but the projector writes the view through JPA: in a test,
which runs in one transaction, the view's `insert` and `update` reach
PostgreSQL only at a flush, and a finder or a view read afterwards
hands back the entity still in the persistence context. Keep
`entityManager.flush()` and `entityManager.clear()` after every `save`
that a kept test follows with a finder or a read of a view, and after
the saves of a test of the stream such as the first one above, where
they send the projector's statements; add them where they are missing.
`findById` alone replays the stream over JDBC and needs neither, which
is why the conflict test reads without them. Do not flush after the
`save` that must fail.

If the aggregate has no operation after its creation, build the
conflict with two new aggregates of the same id: both append at version
0. Leave out the read adapter from `@Import` if the aggregate has none.

### 3.7 Architecture rule

Once per project. Append to `ArchitectureTest`, with the constant next
to the existing ones (it may already have `PERSISTENCE_ADAPTER`):

```java
private static final String EVENT_STORE = "<base package>.infrastructure.adapter.out.eventstore..";
```

```java
@ArchTest
static final ArchRule the_event_store_is_only_used_by_the_persistence_adapter =
        noClasses().that().resideOutsideOfPackages(EVENT_STORE, PERSISTENCE_ADAPTER)
                .should().dependOnClassesThat().resideInAPackage(EVENT_STORE)
                .allowEmptyShould(true);
```

The rules of the base and of `cqrs` already keep the domain free of the
store and the query side away from aggregates.

## 4. Build

```bash
./mvnw -B verify
```

The build passes with the new tests, and the number of output lines
containing `WARN` is the same as before.

## Without Python

Do the manifest steps of [manifest.md](manifest.md) by hand: check that
`[addons.cqrs]` and `[addons.persistence]` exist and that
`architecture.base` is `hexagonal`, then append an empty
`[addons.event-sourcing]` table at the end of `horreo.toml`.
