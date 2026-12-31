# Projections for Java projects

Read models in PostgreSQL, written with one atomic upsert per event and
read through query ports or services. The events arrive through the
listener of `messaging-consumer`, which already deduplicates them with its
inbox. Read [java/messaging.md](java/messaging.md) for the envelope and
names, and [java/migrations.md](java/migrations.md) for migrations.

Sections 1 to 3 show the pieces with the names of the `hexagonal` base.
The section of each base (4 to 7) says where they go and what they are
called there, with what was built on that base and what was not; the
`layered` and `vertical-slice` sections have their own full listings.

The listings leave out the imports of the project's own classes, and
the test listings every import. `DatabaseConfiguration` is in the base
package of the test sources; if the project does not have it, the
`@DataJpaTest` imports `TestcontainersConfiguration`, from the same
package, like its other tests. `DataJpaTest` is
`org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest`;
`JdbcClient` can be injected in such a test. Where a section names "the
consumer's reference", that is the reference of
`add-messaging-consumer`, which is not part of this skill: the
listeners the project already has show the same shape.

`<base package>` is `project.base-package` and `<base package path>` the
same with `/` instead of `.`.

## Before you start

Run the build and make sure it passes:

```bash
./mvnw -B verify
```

## How order and duplicates are handled

- **Duplicates** never reach the projection: the listener's inbox skips
  an event id it has already processed. (A projection fed by the events
  of another module has no inbox; the upsert below absorbs them:
  section 7.)
- **Out of order.** Each row keeps `last_event_at`, the `time` of the
  newest event applied to it. One SQL statement applies an event:
  - facts carried by the event fill their columns whatever the order
    (`coalesce` keeps a value already there);
  - state columns change only if the event is newer than
    `last_event_at`;
  - `last_event_at` becomes the newest of both.
- **State columns that not every event brings** need a time of their own.
  If one event brings the name and the price of a product and another
  only the price, a new price that arrives before an older name would
  keep the old name for ever. Give each group of columns that always
  change together its own time instead of `last_event_at` (`named_at`,
  `priced_at`), null while no event has set the group. The columns of
  the group are nullable too: an event that does not bring them passes
  null, and a `not null` refuses it even when the row exists.

  ```sql
  name     = case when excluded.named_at > coalesce(product_summary.named_at, '-infinity')
                  then excluded.name else product_summary.name end,
  named_at = greatest(product_summary.named_at, excluded.named_at)
  ```

  The change record of section 2 has one nullable `Instant` for each
  group in place of `eventTime`: null for a group the event does not
  bring. The test of the store applies the events in every order.
- An event can arrive before the row exists (a cancellation before the
  placement): the statement inserts the row with what it knows, and fact
  columns are nullable for that reason.

The event `time` is the producer's clock; events of one aggregate come
from one producer, so they are comparable as far as the clocks of its
instances agree: a change published later by an instance whose clock is
behind counts as older, and its state is ignored. Two events with exactly
the same time keep the state of the one applied first.

## When there are no projections yet

On a new project, create only the packages of the base section with
their `package-info.java` files and the architecture rules. The first
projection is added later with sections 1 to 3 and the section of the
base.

- On `layered`, `service.projection` is the only new package: the others
  come from the base and from `cqrs`. Built with Kafka and `cqrs`, and
  then the first projection on top of it.
- On `vertical-slice`, every package is named after a projection or a
  feature, so there is none to create yet, only the architecture rule.
  Built with Kafka and `cqrs`, in a project with nothing to consume, and
  then the first projection on top of it, generated from these listings by
  a script, not by an agent.

**Not built yet** inside a module: there the add-on was only applied
together with its first projection.

## 1. Migration

One table per projection, keyed by the id of what it describes:

```sql
create table order_summary (
    order_id      uuid                     primary key,
    customer_id   uuid,
    total_cents   bigint,
    placed_at     timestamp with time zone,
    status        varchar(16)              not null,
    last_event_at timestamp with time zone not null
);
```

A fact that is a text is a `varchar` wide enough for what the
producer's contract allows, or `text` when the contract gives no
length. `status` gets no `check`: its values are the producer's, and a
new one must reach the table without a migration.

One event changes one row. A list inside the event, or several rows from
one event, is not covered: agree the second table with the user and write
it by hand.

## 2. The store and its upsert

The store applies one change atomically. A change carries the event time,
the facts the event knows (null when it does not) and the state it sets:

```java
public record OrderSummaryChange(UUID orderId, Instant eventTime, UUID customerId, Long totalCents,
        Instant placedAt, String status) {
}
```

The adapter, in the package the base section gives (sections 4 to 7):

```java
@Component
class OrderSummaryProjectionAdapter implements OrderSummaryStore, OrderSummaries {

    private final JdbcClient jdbc;
    …

    @Override
    public void apply(OrderSummaryChange change) {
        jdbc.sql("""
                insert into order_summary (order_id, customer_id, total_cents, placed_at, status, last_event_at)
                values (:orderId, :customerId, :totalCents, :placedAt, :status, :eventTime)
                on conflict (order_id) do update set
                    customer_id   = coalesce(order_summary.customer_id, excluded.customer_id),
                    total_cents   = coalesce(order_summary.total_cents, excluded.total_cents),
                    placed_at     = coalesce(order_summary.placed_at, excluded.placed_at),
                    status        = case when excluded.last_event_at > order_summary.last_event_at
                                         then excluded.status else order_summary.status end,
                    last_event_at = greatest(order_summary.last_event_at, excluded.last_event_at)
                """)
                .param("orderId", change.orderId())
                .param("customerId", change.customerId())
                .param("totalCents", change.totalCents())
                .param("placedAt", change.placedAt() == null ? null : Timestamp.from(change.placedAt()))
                .param("status", change.status())
                .param("eventTime", Timestamp.from(change.eventTime()))
                .update();
    }

    @Override
    public Optional<OrderSummaryView> findById(UUID orderId) {
        return jdbc.sql("select … from order_summary where order_id = :orderId")
                .param("orderId", orderId)
                .query((rs, row) -> new OrderSummaryView(…))
                .optional();
    }
}
```

Pass `null` instants as `null`, and the rest as `java.sql.Timestamp`: the
PostgreSQL driver does not accept `Instant` parameters. Map nullable
numeric columns with `rs.getObject(column, Long.class)`.

## 3. The handler and the listener

A **projection handler** turns each event into a change. It holds the
decisions about what each event contributes, so it is plain code with a
unit test:

```java
public class OrderSummaryProjector implements OrderSummaryProjection {

    private final OrderSummaryStore store;
    …

    @Override
    public void orderPlaced(OrderPlacedFact fact) {
        store.apply(new OrderSummaryChange(fact.orderId(), fact.occurredAt(), fact.customerId(),
                fact.totalCents(), fact.occurredAt(), "PENDING"));
    }

    @Override
    public void orderCancelled(OrderCancelledFact fact) {
        store.apply(new OrderSummaryChange(fact.orderId(), fact.occurredAt(), null, null, null, "CANCELLED"));
    }
}
```

The facts (`OrderPlacedFact`…) are records of JDK types next to the
projection port; the listener builds them from the payload records and
the envelope's `time`.

In the existing listener, add one `case` per event type that calls the
projection port, inside the same transaction as the inbox. (On
`vertical-slice` the listener is a new one, of the feature that keeps
the projection, with its own payload records, and a feature that
handles the same event as a command keeps its own listener: section 6.) An event may
feed a projection and trigger a command: call both in the same `case`.
Add the payload records of new events next to the existing ones, add to
existing payload records the fields the projection needs (only fields the
producer's contract has), and bind the new types if the subscription does
not already cover them. In the record of a new event, a field that the
contract requires is marked, and the record gets its test, as *A field
that the contract requires* in [java/messaging.md](java/messaging.md)
says: without the mark, an event that lacks it leaves a `null` in the
projection. An event that the listener already handles gets no new mark:
a field added for the projection is a wrapper type, also in the fact,
because an event without it must still do the work it did before.

## 4. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md). Projections get their own
sub-packages, next to `command` and `query` from `cqrs`:

| Piece | Package |
|---|---|
| Projection port and facts (`OrderSummaryProjection`, `OrderPlacedFact`) | `<inbound ports>.projection` |
| Projection handler (`OrderSummaryProjector`) | `<use cases>.projection` |
| Store port and change (`OrderSummaryStore`, `OrderSummaryChange`) | `<outbound ports>.projection` |
| Query port and view (`FindOrderSummaryQuery`, `OrderSummaryView`) | `<inbound ports>.query` |
| Query handler (`FindOrderSummaryService`) | `<use cases>.query` |
| Read port (`OrderSummaries`) | `<outbound ports>.query` |
| Adapter implementing the store and the read port | `<outbound adapters>.persistence` |

Create a `package-info.java` for each new package, in the style of the
ones `cqrs` created.

Register the handler and the query in the configuration package's
`UseCaseConfiguration`: the projection with
`UseCaseTransactions.readWrite`, the query with `readOnly`.

**When no listener reads the source yet**, write one, and before it what
*A source that no feature reads yet*, at the end of section 6, lists for
Kafka; its table also says what is missing when the project has no
listener at all. On this base:

| There | On `hexagonal` |
|---|---|
| `Destinations`, in `shared.messaging` | In `<adapters>.messaging`, next to `EventEnvelope`: [java/messaging.md](java/messaging.md) says which package that is |
| `MessagingConfiguration`, in `shared.messaging` | In the configuration package |
| A feature reads the source | A listener of the service reads it |
| `TrackOrderSummaryListener`, with its payload records in the feature | The same class (its listing is in section 6) named after the source, `OrderEventsListener`, with its payload records in `<inbound adapters>.messaging`. Its last constructor parameter is the port `OrderSummaryProjection` |
| `CONSUMER` is the feature, `track-order-summary` | The source and `-listener`, `order-events-listener`, in the listener and in the test |
| With RabbitMQ, the constants `TRACK_ORDER_SUMMARY_…`, the queue `shipping.track-order-summary` and the beans named after the feature | Named after the source: `ORDER_EVENTS_QUEUE` and `ORDER_EVENTS_DEAD_LETTERS`, `shipping.order-events`, `orderEventsQueue` |
| The group `"${spring.application.name}." + CONSUMER` | `"${spring.application.name}"`, one for all the listeners of the service. If another listener has another form, follow it |
| The test reads the store with `findById` | It reads the query port with `find` |

A project that already publishes with Kafka has `Destinations`, the test
dependencies and the container: add only the constants and the beans of
the new topic, whatever the table of section 6 says. Reword the
`info.description` of `asyncapi.yaml`, and the `package-info.java` of the
packages that gain the sub-packages above, if what they say stops being
true. Built with Kafka, cold, in a project that already published and
where `messaging-consumer` had been applied with nothing to consume; and
with RabbitMQ, cold, in one that did not publish. Not built: with
RabbitMQ, a project that already publishes.

**Tests.**

- The projector, with an in-memory store that records the changes.
- The adapter, with `@DataJpaTest` (or `@JdbcTest`) and the container
  database: apply the cancellation before the placement, then the
  placement again, and check the row is cancelled with the facts filled
  in.
- Through the broker, in the consumer's integration test: publish the
  events out of order and read the row through the query port.

### Architecture rules for `hexagonal`

Append to `ArchitectureTest`, with constants for the projection
packages:

```java
private static final String PROJECTION_SIDE_IN = "<inbound ports>.projection..";
private static final String PROJECTION_HANDLERS = "<use cases>.projection..";
```

```java
@ArchTest
static final ArchRule projections_do_not_depend_on_the_command_side =
        noClasses().that().resideInAPackage(PROJECTION_HANDLERS)
                .should().dependOnClassesThat().resideInAnyPackage(COMMAND_SIDE_IN, COMMAND_HANDLERS)
                .allowEmptyShould(true);

@ArchTest
static final ArchRule the_command_side_does_not_depend_on_projections =
        noClasses().that().resideInAnyPackage(COMMAND_SIDE_IN, COMMAND_HANDLERS)
                .should().dependOnClassesThat().resideInAnyPackage(PROJECTION_SIDE_IN, PROJECTION_HANDLERS)
                .allowEmptyShould(true);

@ArchTest
static final ArchRule projection_ports_use_only_jdk_types =
        classes().that().resideInAPackage(PROJECTION_SIDE_IN)
                .should().onlyDependOnClassesThat().resideInAnyPackage(PROJECTION_SIDE_IN, "java..")
                .allowEmptyShould(true);
```

## 5. Base `layered`

Built with Kafka: inside a layered module of a `modular-monolith`
(section 7), cold, one projection fed by two event types of a source the
module's listener already read; and in a project whose base is `layered`,
one projection fed by two event types, written together with the
listener. Then, with Kafka and `cqrs`, in new projects where the add-on
had been applied before any projection, each fed by two event types: from
a source that nothing read, with the first listener of the project (once
in a project that publishes, with a query by id, and once in one that
does not, without that query, and again cold) and with a listener next
to the one of another source; and from a source a listener already read,
without a query by id. With RabbitMQ and `cqrs`, cold, in a project that
does not publish: from a source that nothing read, with the first
listener of the project and a query by id. **Not built yet** with
RabbitMQ: a project that publishes, one without `cqrs`, and a source that
a listener already reads.

| Piece | Package |
|---|---|
| Projection service (the projector, `OrderSummaryProjector`) and its facts | `<base package>.service.projection` |
| Store, change and row (`OrderSummaryStore`, `OrderSummaryChange`, `OrderSummaryRow`) | `<base package>.repository` |
| Query service and view (`OrderSummaryQueryService`, `OrderSummaryView`) | `<base package>.service.query` |

The change and the row are records of `repository`, not of `service`:
a repository class never depends on a service, and
`layers_are_only_accessed_from_the_layer_above` fails if the store
takes or returns a record of `service.projection` or `service.query`.
The projector builds the change; the query service maps the row to the
view.

`service.projection` is a new package and gets a `package-info.java`:

```java
/**
 * Projection services: they keep the read models up to date with the events of other services. Each method
 * turns one event into one change of a projection, in a read-write transaction.
 *
 * <p>Called by the listeners. Never used by the command services, and never the source of their decisions.
 */
package <base package>.service.projection;
```

**The projector** is a `@Service` with one `@Transactional` method per
event type; each takes a fact, a public record of JDK types in the same
package:

```java
package <base package>.service.projection;

import java.time.Instant;
import java.util.UUID;

/**
 * An order was placed: what the summary keeps of it, and when it happened.
 */
public record OrderPlacedFact(UUID orderId, UUID customerId, long totalCents, Instant occurredAt) {
}
```

```java
package <base package>.service.projection;

import java.time.Instant;
import java.util.UUID;

/**
 * An order was cancelled, and when.
 */
public record OrderCancelledFact(UUID orderId, Instant occurredAt) {
}
```

```java
package <base package>.service.projection;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decides what each order event contributes to the order summary.
 */
@Service
public class OrderSummaryProjector {

    private final OrderSummaryStore store;

    public OrderSummaryProjector(OrderSummaryStore store) {
        this.store = store;
    }

    @Transactional
    public void orderPlaced(OrderPlacedFact fact) {
        store.apply(new OrderSummaryChange(fact.orderId(), fact.occurredAt(), fact.customerId(),
                fact.totalCents(), fact.occurredAt(), "PENDING"));
    }

    @Transactional
    public void orderCancelled(OrderCancelledFact fact) {
        store.apply(new OrderSummaryChange(fact.orderId(), fact.occurredAt(), null, null, null, "CANCELLED"));
    }
}
```

**The store** is a class of `repository` that uses `JdbcClient`, with
the change it applies and the row it returns next to it:

```java
package <base package>.repository;

import java.time.Instant;
import java.util.UUID;

/**
 * What one event changes in the summary of an order: the facts it knows (null when it does not) and the status
 * it sets.
 */
public record OrderSummaryChange(UUID orderId, Instant eventTime, UUID customerId, Long totalCents,
        Instant placedAt, String status) {
}
```

```java
package <base package>.repository;

import java.time.Instant;
import java.util.UUID;

/**
 * A row of the order summary table. Facts are null until their event arrives.
 */
public record OrderSummaryRow(UUID orderId, UUID customerId, Long totalCents, Instant placedAt, String status) {
}
```

```java
package <base package>.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Writes and reads the order summary table. Each change is one upsert that never moves the status backwards.
 */
@Repository
public class OrderSummaryStore {

    private final JdbcClient jdbc;

    public OrderSummaryStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void apply(OrderSummaryChange change) {
        jdbc.sql("""
                insert into order_summary (order_id, customer_id, total_cents, placed_at, status, last_event_at)
                values (:orderId, :customerId, :totalCents, :placedAt, :status, :eventTime)
                on conflict (order_id) do update set
                    customer_id   = coalesce(order_summary.customer_id, excluded.customer_id),
                    total_cents   = coalesce(order_summary.total_cents, excluded.total_cents),
                    placed_at     = coalesce(order_summary.placed_at, excluded.placed_at),
                    status        = case when excluded.last_event_at > order_summary.last_event_at
                                         then excluded.status else order_summary.status end,
                    last_event_at = greatest(order_summary.last_event_at, excluded.last_event_at)
                """)
                .param("orderId", change.orderId())
                .param("customerId", change.customerId())
                .param("totalCents", change.totalCents())
                .param("placedAt", timestamp(change.placedAt()))
                .param("status", change.status())
                .param("eventTime", timestamp(change.eventTime()))
                .update();
    }

    public Optional<OrderSummaryRow> findById(UUID orderId) {
        return jdbc.sql("""
                select order_id, customer_id, total_cents, placed_at, status from order_summary
                where order_id = :orderId
                """)
                .param("orderId", orderId)
                .query((rs, row) -> new OrderSummaryRow(rs.getObject("order_id", UUID.class),
                        rs.getObject("customer_id", UUID.class), rs.getObject("total_cents", Long.class),
                        instant(rs.getTimestamp("placed_at")), rs.getString("status")))
                .optional();
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
```

**The query** is a service of `service.query` that returns a view:

```java
package <base package>.service.query;

import java.time.Instant;
import java.util.UUID;

/**
 * The summary of an order as callers read it. Facts are null until their event arrives.
 */
public record OrderSummaryView(UUID orderId, UUID customerId, Long totalCents, Instant placedAt, String status) {
}
```

```java
package <base package>.service.query;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the summary of an order.
 */
@Service
public class OrderSummaryQueryService {

    private final OrderSummaryStore store;

    public OrderSummaryQueryService(OrderSummaryStore store) {
        this.store = store;
    }

    @Transactional(readOnly = true)
    public Optional<OrderSummaryView> find(UUID orderId) {
        return store.findById(orderId).map(row -> new OrderSummaryView(row.orderId(), row.customerId(),
                row.totalCents(), row.placedAt(), row.status()));
    }
}
```

**The listener** gets the projector as one more constructor parameter
and calls it as section 3 says, next to the service call that may
already be in the `case`:

```java
case ORDER_PLACED -> {
    var placed = reader.payload(envelope, OrderPlacedV1.class);
    shipments.prepare(placed.orderId());
    orderSummary.orderPlaced(new OrderPlacedFact(placed.orderId(), placed.customerId(),
            placed.totalCents(), envelope.time()));
}
case ORDER_CANCELLED -> {
    var cancelled = reader.payload(envelope, OrderCancelledV1.class);
    orderSummary.orderCancelled(new OrderCancelledFact(cancelled.orderId(), envelope.time()));
}
```

**When no listener reads the source yet**, write one, and before it what
*A source that no feature reads yet*, at the end of section 6, lists for
Kafka; its table also says what is missing when the project has no
listener at all. On this base:

| There | On `layered` |
|---|---|
| `Destinations`, in `shared.messaging` | In `messaging` |
| `MessagingConfiguration`, in `shared.messaging` | In `config` |
| A feature reads the source | A listener of the service reads it |
| `TrackOrderSummaryListener`, with its payload records in the feature | The same class (its listing is in section 6) named after the source, `OrderEventsListener`, with its payload records in `messaging.listener`. Its last constructor parameter is `OrderSummaryProjector` |
| `CONSUMER` is the feature, `track-order-summary` | The source and `-listener`, `order-events-listener`, in the listener and in the test |
| With RabbitMQ, the constants `TRACK_ORDER_SUMMARY_…`, the queue `shipping.track-order-summary` and the beans named after the feature | Named after the source: `ORDER_EVENTS_QUEUE` and `ORDER_EVENTS_DEAD_LETTERS`, `shipping.order-events`, `orderEventsQueue` |
| The group `"${spring.application.name}." + CONSUMER` | `"${spring.application.name}"`, one for all the listeners of the service. If another listener has another form, follow it |
| The test reads the store with `findById` | It reads the query service with `find`; the store without a query by id, as *Tests* says |

A new event type also gets its constant in the listener, its payload
record in `messaging.listener`, with the fields the module reads, and
its message in `asyncapi.yaml` (in the channel, in the `receive`
operation and in the components, with its schema); the `summary` of a
message that now also feeds the projection says so.
Reword the `package-info.java` of `service` and of `messaging.listener`
if what they say stops being true (that the classes of `service` live
in `command` and `query`, that a listener calls one service method per
event).

**Tests.**

- `OrderSummaryProjectorTest`, in `service.projection` of the test
  sources, with a Mockito mock of the store, one test per event type:

  ```java
  class OrderSummaryProjectorTest {

      private final OrderSummaryStore store = mock(OrderSummaryStore.class);
      private final OrderSummaryProjector projector = new OrderSummaryProjector(store);

      @Test
      void aPlacedOrderContributesItsFactsAndIsPending() {
          var placed = new OrderPlacedFact(UUID.randomUUID(), UUID.randomUUID(), 2400, Instant.now());

          projector.orderPlaced(placed);

          verify(store).apply(new OrderSummaryChange(placed.orderId(), placed.occurredAt(), placed.customerId(),
                  2400L, placed.occurredAt(), "PENDING"));
      }

      @Test
      void aCancellationContributesOnlyItsStatus() {
          var cancelled = new OrderCancelledFact(UUID.randomUUID(), Instant.now());

          projector.orderCancelled(cancelled);

          verify(store).apply(new OrderSummaryChange(cancelled.orderId(), cancelled.occurredAt(), null, null,
                  null, "CANCELLED"));
      }
  }
  ```

- `OrderSummaryStoreTest`, in `repository` of the test sources, against
  the container database:

  ```java
  @DataJpaTest
  @Import({DatabaseConfiguration.class, OrderSummaryStore.class})
  class OrderSummaryStoreTest {

      private static final Instant PLACED_AT = Instant.now().truncatedTo(ChronoUnit.MICROS);
      private static final Instant CANCELLED_AT = PLACED_AT.plus(Duration.ofMinutes(5));

      @Autowired
      OrderSummaryStore store;

      @Test
      void appliesEventsInOrder() {
          var orderId = UUID.randomUUID();
          var customerId = UUID.randomUUID();

          store.apply(placed(orderId, customerId));
          store.apply(cancelled(orderId));

          assertThat(store.findById(orderId))
                  .contains(new OrderSummaryRow(orderId, customerId, 2400L, PLACED_AT, "CANCELLED"));
      }

      @Test
      void anOlderEventArrivingLateFillsInFactsButDoesNotMoveTheStatusBack() {
          var orderId = UUID.randomUUID();
          var customerId = UUID.randomUUID();

          store.apply(cancelled(orderId));
          assertThat(store.findById(orderId))
                  .contains(new OrderSummaryRow(orderId, null, null, null, "CANCELLED"));

          store.apply(placed(orderId, customerId));
          store.apply(placed(orderId, customerId));

          assertThat(store.findById(orderId))
                  .contains(new OrderSummaryRow(orderId, customerId, 2400L, PLACED_AT, "CANCELLED"));
      }

      @Test
      void findsNothingForAnUnknownOrder() {
          assertThat(store.findById(UUID.randomUUID())).isEmpty();
      }

      private static OrderSummaryChange placed(UUID orderId, UUID customerId) {
          return new OrderSummaryChange(orderId, PLACED_AT, customerId, 2400L, PLACED_AT, "PENDING");
      }

      private static OrderSummaryChange cancelled(UUID orderId) {
          return new OrderSummaryChange(orderId, CANCELLED_AT, null, null, null, "CANCELLED");
      }
  }
  ```

  The instants are truncated to microseconds, which is what PostgreSQL
  keeps.

- The query service has no test of its own: the integration test
  reads through it. Without a query by id, it has one: below.
- Through the broker, one more test in the integration test of the
  source (`<Source>EventsConsumingIntegrationTest`), with the query
  service injected as `orderSummaries`. It sends the newer event first
  and the older one twice with the same event id, waits for an event
  sent after them, and reads the projection through the query service:

  ```java
  @Test
  void keepsTheOrderSummaryCancelledWhenTheCancellationArrivesFirstAndThePlacementTwice() {
      var orderId = UUID.randomUUID();
      var customerId = UUID.randomUUID();
      var placedEventId = UUID.randomUUID().toString();
      send(orderId, orderCancelled(UUID.randomUUID().toString(), orderId));
      send(orderId, orderPlaced(placedEventId, orderId, customerId));
      send(orderId, orderPlaced(placedEventId, orderId, customerId));
      var laterOrderId = UUID.randomUUID();
      send(laterOrderId, orderPlaced(UUID.randomUUID().toString(), laterOrderId, UUID.randomUUID()));

      await().atMost(Duration.ofSeconds(30)).until(() -> orderSummaries.find(laterOrderId).isPresent());
      assertThat(orderSummaries.find(laterOrderId)).get()
              .satisfies(summary -> assertThat(summary.status()).isEqualTo("PENDING"));
      assertThat(orderSummaries.find(orderId)).contains(new OrderSummaryView(orderId, customerId, 2400L,
              Instant.parse("2026-11-25T10:00:00Z"), "CANCELLED"));
      assertThat(jdbc.sql("select count(*) from inbox_event where event_id = :id and consumer = :consumer")
              .param("id", placedEventId).param("consumer", CONSUMER).query(Long.class).single()).isEqualTo(1);
      assertThat(jdbc.sql("select count(*) from order_summary where order_id = :id").param("id", orderId)
              .query(Long.class).single()).isEqualTo(1);
  }
  ```

  The test compares the whole view: no other test follows the facts from
  the payload to the table and back through the query service.
  `orderPlaced` and `orderCancelled` build the envelopes as the existing
  helpers of that test do, with the `time` of the cancellation
  (`2026-11-25T10:05:00Z`) after the `time` of the placement
  (`2026-11-25T10:00:00Z`). `orderPlaced` takes the customer id as its
  third parameter; if the project has that helper without it, add an
  overload, so that the existing tests do not change. `CONSUMER` is the
  constant of the listener, copied into the test. Events of one order
  are sent with the same record key or routing, so they arrive in the
  order they were sent.
- **Without a query by id**, keep `findById` in the store: the test
  through the broker injects the store as `orderSummaries`, reads with
  `findById` and compares an `OrderSummaryRow`. A query that returns
  several rows is one more method of the store, with the order and the
  test that section 6 gives it. Nothing then reads through the query
  service, so it gets a test with a Mockito mock of the store, like
  `FindOrderSummaryQueryHandlerTest` of section 6, that compares the whole
  view.

### Architecture rules for `layered`

Append to `ArchitectureTest`, with a constant
`PROJECTION_SERVICES = "<base package>.service.projection.."`:

```java
@ArchTest
static final ArchRule command_services_do_not_depend_on_projections =
        noClasses().that().resideInAPackage(COMMAND_SERVICES)
                .should().dependOnClassesThat().resideInAPackage(PROJECTION_SERVICES)
                .allowEmptyShould(true);

@ArchTest
static final ArchRule projections_do_not_depend_on_command_services =
        noClasses().that().resideInAPackage(PROJECTION_SERVICES)
                .should().dependOnClassesThat().resideInAPackage(COMMAND_SERVICES)
                .allowEmptyShould(true);
```

## 6. Base `vertical-slice`

Built with Kafka: cold, on a copy of `java-vertical-slice-inventory`
whose handlers had been renamed by hand as `add-cqrs` says, one
projection fed by two event types of a topic that another feature
already read, and one query. Then in a new project generated with the
skills, whose consumer had been applied with nothing to consume: one
projection fed by two event types of a topic that no feature read, and
one query that returns a list. Then, in a project with `rest-api` made
from the shared code of that example, with another model and with `cqrs`
added by hand, whose command feature already read a topic: one
projection fed by two event types of another topic, which no feature
read, and one fed by a single event type, once of the topic already read
and once of one that no feature read, each with its query. Then in a
project with the consumer of horreo 0.4.0, whose feature already read a
topic: one projection fed by two event types of another topic, which no
feature read, with the producer listener that older projects lack. Then
in another with that consumer applied with nothing to consume: one
projection fed by two event types of the first source it reads. With
RabbitMQ, in a new project: one projection fed by two event types of a
source that no feature read, the first of the project, and one fed by a
single event type of a second source, each with its query; the same
again, cold, in a new project that does not publish and whose consumer
had been applied with nothing to consume. **Not built yet:** with
RabbitMQ, a project that already exists, and a source that a feature
already reads.

A projection is written by one feature and read by others, so its table
access is shared:

| Piece | Package |
|---|---|
| Store with the upsert and the read queries (`OrderSummaryStore`, a class using `JdbcClient`), the change record and the views | `<base package>.shared.<projection>`, for example `shared.ordersummary` |
| The feature that keeps the projection up to date: `<Feature>Listener`, `<Feature>Projector`, its facts and its payload records | `<base package>.features.<feature>`, for example `features.trackordersummary` |
| Each query over the projection: `<Feature>QueryHandler` | Its own feature, for example `features.findordersummary` |

One feature keeps one projection. The feature is named after what it
does (`track order summary`), and a query feature after its question
(`find order summary`).

**The store, the change and the view** are `public`, because features
use them from other packages. The new `shared.<projection>` package
gets a `package-info.java`:

```java
/**
 * The order summary projection: a read model of the orders of orders-service, kept by one feature and read by
 * others. Holds the store with its upsert and its read queries, the change it applies and the views it returns.
 */
package <base package>.shared.ordersummary;
```

```java
package <base package>.shared.ordersummary;

import java.time.Instant;
import java.util.UUID;

/**
 * What one event changes in the summary of an order: the facts it knows (null when it does not) and the status
 * it sets.
 */
public record OrderSummaryChange(UUID orderId, Instant eventTime, UUID customerId, Long totalCents,
        Instant placedAt, String status) {
}
```

```java
package <base package>.shared.ordersummary;

import java.time.Instant;
import java.util.UUID;

/**
 * The summary of an order as callers read it. Facts are null until their event arrives.
 */
public record OrderSummaryView(UUID orderId, UUID customerId, Long totalCents, Instant placedAt, String status) {
}
```

```java
package <base package>.shared.ordersummary;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Writes and reads the order summary table. Each change is one upsert that never moves the status backwards.
 */
@Component
public class OrderSummaryStore {

    private final JdbcClient jdbc;

    OrderSummaryStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void apply(OrderSummaryChange change) {
        jdbc.sql("""
                insert into order_summary (order_id, customer_id, total_cents, placed_at, status, last_event_at)
                values (:orderId, :customerId, :totalCents, :placedAt, :status, :eventTime)
                on conflict (order_id) do update set
                    customer_id   = coalesce(order_summary.customer_id, excluded.customer_id),
                    total_cents   = coalesce(order_summary.total_cents, excluded.total_cents),
                    placed_at     = coalesce(order_summary.placed_at, excluded.placed_at),
                    status        = case when excluded.last_event_at > order_summary.last_event_at
                                         then excluded.status else order_summary.status end,
                    last_event_at = greatest(order_summary.last_event_at, excluded.last_event_at)
                """)
                .param("orderId", change.orderId())
                .param("customerId", change.customerId())
                .param("totalCents", change.totalCents())
                .param("placedAt", timestamp(change.placedAt()))
                .param("status", change.status())
                .param("eventTime", timestamp(change.eventTime()))
                .update();
    }

    public Optional<OrderSummaryView> findById(UUID orderId) {
        return jdbc.sql("""
                select order_id, customer_id, total_cents, placed_at, status from order_summary
                where order_id = :orderId
                """)
                .param("orderId", orderId)
                .query((rs, row) -> new OrderSummaryView(rs.getObject("order_id", UUID.class),
                        rs.getObject("customer_id", UUID.class), rs.getObject("total_cents", Long.class),
                        instant(rs.getTimestamp("placed_at")), rs.getString("status")))
                .optional();
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
```

**The feature that keeps the projection.** Its classes are
package-private. The payload records hold only what this feature reads,
even when another feature has a record of the same event:

```java
package <base package>.features.trackordersummary;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.UUID;

/**
 * What this feature reads from the payload of {@code io.github.corobo.shop.orders.order-placed.v1}.
 */
record OrderPlacedV1(@JsonSetter(nulls = Nulls.FAIL) UUID orderId, @JsonSetter(nulls = Nulls.FAIL) UUID customerId,
        long totalCents) {
}
```

```java
package <base package>.features.trackordersummary;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.UUID;

/**
 * What this feature reads from the payload of {@code io.github.corobo.shop.orders.order-cancelled.v1}.
 */
record OrderCancelledV1(@JsonSetter(nulls = Nulls.FAIL) UUID orderId) {
}
```

`@JsonSetter` refuses an event without a field that its contract
requires; without it the projection would store the `null`. Which fields
carry it, and the test of each record, are in *A field that the contract
requires* in [java/messaging.md](java/messaging.md).

The facts are records of JDK types in the feature, one per event type,
each with the time the event happened:

```java
package <base package>.features.trackordersummary;

import java.time.Instant;
import java.util.UUID;

/**
 * An order was placed: what the summary keeps of it, and when it happened.
 */
record OrderPlacedFact(UUID orderId, UUID customerId, long totalCents, Instant occurredAt) {
}
```

```java
package <base package>.features.trackordersummary;

import java.time.Instant;
import java.util.UUID;

/**
 * An order was cancelled, and when.
 */
record OrderCancelledFact(UUID orderId, Instant occurredAt) {
}
```

The projector is the handler of section 3 as a `@Component` whose
methods are `@Transactional`. It is named `…Projector`, not
`…Handler`, so that the `cqrs` rule about handlers does not apply to
it:

```java
package <base package>.features.trackordersummary;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decides what each order event contributes to the order summary.
 */
@Component
class TrackOrderSummaryProjector {

    private final OrderSummaryStore store;

    TrackOrderSummaryProjector(OrderSummaryStore store) {
        this.store = store;
    }

    @Transactional
    void orderPlaced(OrderPlacedFact fact) {
        store.apply(new OrderSummaryChange(fact.orderId(), fact.occurredAt(), fact.customerId(),
                fact.totalCents(), fact.occurredAt(), "PENDING"));
    }

    @Transactional
    void orderCancelled(OrderCancelledFact fact) {
        store.apply(new OrderSummaryChange(fact.orderId(), fact.occurredAt(), null, null, null, "CANCELLED"));
    }
}
```

The listener is the one the `vertical-slice` section of the consumer's
reference describes: its own `CONSUMER`, the feature name in kebab case, and with
Kafka its own consumer group, so it receives every record of the topic
whatever the other features do. It has one `case` per event type that
feeds the projection and calls the projector inside the inbox
transaction. With Kafka:

```java
package <base package>.features.trackordersummary;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Keeps the order summary up to date with the order events, each event id applied once.
 */
@Component
class TrackOrderSummaryListener {

    static final String CONSUMER = "track-order-summary";
    static final String ORDER_PLACED = "io.github.corobo.shop.orders.order-placed.v1";
    static final String ORDER_CANCELLED = "io.github.corobo.shop.orders.order-cancelled.v1";

    private static final Logger log = LoggerFactory.getLogger(TrackOrderSummaryListener.class);

    private final EventReader reader;
    private final Inbox inbox;
    private final TransactionTemplate transaction;
    private final TrackOrderSummaryProjector projector;

    TrackOrderSummaryListener(EventReader reader, Inbox inbox, TransactionTemplate transaction,
            TrackOrderSummaryProjector projector) {
        this.reader = reader;
        this.inbox = inbox;
        this.transaction = transaction;
        this.projector = projector;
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
                case ORDER_PLACED -> {
                    var placed = reader.payload(envelope, OrderPlacedV1.class);
                    projector.orderPlaced(new OrderPlacedFact(placed.orderId(), placed.customerId(),
                            placed.totalCents(), envelope.time()));
                }
                case ORDER_CANCELLED -> {
                    var cancelled = reader.payload(envelope, OrderCancelledV1.class);
                    projector.orderCancelled(new OrderCancelledFact(cancelled.orderId(), envelope.time()));
                }
                default -> log.debug("Ignoring event type {}", envelope.type());
            }
        });
    }
}
```

`Destinations`, `EventReader` and `Inbox` are the ones of
`shared.messaging`. The topic, its dead-letter topic and its test topic
exist already when another feature reads the source; when none does,
write them first, as *A source that no feature reads yet* says at the
end of this section. In
`asyncapi.yaml`, add the message of each new event type to the channel
and to its `receive` operation, add to the schema of an event another
feature already read the fields this feature reads (one event has one
schema, with the fields of every feature that reads it), and say in the
`summary` of each message what the projection keeps of it. The new
feature packages get no `package-info.java`.

**Each query is a feature** with a query handler that reads through the
store:

```java
package <base package>.features.findordersummary;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds the summary of an order, if any event about it has arrived.
 */
@Component
class FindOrderSummaryQueryHandler {

    private final OrderSummaryStore store;

    FindOrderSummaryQueryHandler(OrderSummaryStore store) {
        this.store = store;
    }

    @Transactional(readOnly = true)
    Optional<OrderSummaryView> find(UUID orderId) {
        return store.findById(orderId);
    }
}
```

A query that returns several rows is one more method of the store: its
`select` ends in an `order by` whose last column is the key, and
`.list()` takes the place of `.optional()`. The store test covers it,
with a row that matches and one that does not. Keep `findById` also when
no query uses it: the tests read the projection through it.

No endpoint is written: `generate-endpoint` adds one to the query
feature.

**Tests.**

- `OrderSummaryStoreTest`, in `shared.<projection>` of the test
  sources. Its listing is the store test under **Tests** in section 5,
  with `OrderSummaryView` in the place of `OrderSummaryRow`. A
  projection fed by one event that comes once has another test: *Fed by
  one event that comes once*, below.
- `TrackOrderSummaryProjectorTest`, in the feature's package of the
  test sources. Its listing is the projector test of section 5, with
  `TrackOrderSummaryProjector` in the place of `OrderSummaryProjector`.
- `FindOrderSummaryQueryHandlerTest`, in the query feature's package,
  with a Mockito mock of the store:

  ```java
  class FindOrderSummaryQueryHandlerTest {

      private final OrderSummaryStore store = mock(OrderSummaryStore.class);
      private final FindOrderSummaryQueryHandler handler = new FindOrderSummaryQueryHandler(store);

      @Test
      void returnsTheSummaryTheStoreHolds() {
          var summary = new OrderSummaryView(UUID.randomUUID(), UUID.randomUUID(), 2400L, Instant.now(), "PENDING");
          when(store.findById(summary.orderId())).thenReturn(Optional.of(summary));

          assertThat(handler.find(summary.orderId())).contains(summary);
          assertThat(handler.find(UUID.randomUUID())).isEmpty();
      }
  }
  ```

- Through the broker, one more test in the integration test of the
  source (`<Source>EventsConsumingIntegrationTest`, in the base package
  of the test sources). The handlers are package-private, so the test
  injects the store as `orderSummaries` and reads the projection with
  `findById`:

  ```java
  @Test
  void keepsTheOrderSummaryCancelledWhenTheCancellationArrivesFirstAndThePlacementTwice() {
      var orderId = UUID.randomUUID();
      var customerId = UUID.randomUUID();
      var placedEventId = UUID.randomUUID().toString();
      send(orderId, orderCancelled(UUID.randomUUID().toString(), orderId));
      send(orderId, orderPlaced(placedEventId, orderId, customerId));
      send(orderId, orderPlaced(placedEventId, orderId, customerId));
      var laterOrderId = UUID.randomUUID();
      send(laterOrderId, orderPlaced(UUID.randomUUID().toString(), laterOrderId, UUID.randomUUID()));

      await().atMost(Duration.ofSeconds(30)).until(() -> orderSummaries.findById(laterOrderId).isPresent());
      assertThat(orderSummaries.findById(laterOrderId)).get()
              .satisfies(summary -> assertThat(summary.status()).isEqualTo("PENDING"));
      assertThat(orderSummaries.findById(orderId)).contains(new OrderSummaryView(orderId, customerId, 2400L,
              Instant.parse("2026-11-25T10:00:00Z"), "CANCELLED"));
      assertThat(inboxRows(placedEventId, "track-order-summary")).isEqualTo(1);
      assertThat(jdbc.sql("select count(*) from order_summary where order_id = :id").param("id", orderId)
              .query(Long.class).single()).isEqualTo(1);
  }

  private long inboxRows(String eventId, String consumer) {
      return jdbc.sql("select count(*) from inbox_event where event_id = :id and consumer = :consumer")
              .param("id", eventId).param("consumer", consumer).query(Long.class).single();
  }
  ```

  The test compares the whole view: no other test sees a fact that the
  listener drops when it maps the payload. The helpers that build the
  envelopes follow the ones the test already has, with an overload if
  `orderPlaced` lacks the customer id; the `time` of the event sent first
  is later than the `time` of the one sent after it.

**An existing test changes.** The new feature is one more consumer of
the source, and its listener records in the inbox every event of the
topic, also the types it ignores: an event now leaves one inbox row per
feature that listens to the source. A test that counted the inbox rows of an
event id without naming the consumer can find two: make it count the rows
of its own consumer (`inboxRows(eventId, "reserve-stock")`). That
changes an existing test and needs confirmation. A record that no
feature can read now reaches the dead-letter topic once per consumer
group; a test that looks for it with `contains` needs no change. A test
of a database that cannot be reached (a `@MockitoSpyBean` of
`TransactionTemplate`) needs as many failures more as it has for one
consumer (four by default): with fewer, it can pass without proving
anything. (In
a vertical-slice module the existing tests already name their consumer:
section 7.)

### Architecture rules for `vertical-slice`

Append to `ArchitectureTest`:

```java
@ArchTest
static final ArchRule command_handlers_do_not_read_projections =
        noClasses().that().haveSimpleNameEndingWith("CommandHandler")
                .should().dependOnClassesThat().haveSimpleNameEndingWith("Store")
                .allowEmptyShould(true);
```

It relies on the store being named `<Projection>Store`.

### Fed by one event that comes once

A projection fed only by, say, the placement of an order has no order of
events to test. All its columns are facts: it has no `status`, and
`last_event_at` guards nothing until a second event type feeds the
projection. The table, the change, the view and the statement of the
store are the ones of this section without the `status`.

When the event is applied again with other data, each fact keeps the
first value that arrived, whether the repeated event is newer or older;
only `last_event_at` moves, to the newest of both. If the
producer can announce the same thing again and the newer data must win,
those columns are state, not facts: agree it with the user before
writing the statement.

In the store test, this test takes the place of `appliesEventsInOrder`
and of the one about an older event that arrives late:

```java
@Test
void thePlacementAppliedAgainWithOtherDataChangesNothing() {
    var orderId = UUID.randomUUID();
    var customerId = UUID.randomUUID();

    store.apply(placed(orderId, PLACED_AT, customerId, 2400L));
    store.apply(placed(orderId, PLACED_AT, UUID.randomUUID(), 1L));
    store.apply(placed(orderId, PLACED_AT.plus(Duration.ofMinutes(5)), UUID.randomUUID(), 2L));
    store.apply(placed(orderId, PLACED_AT.minus(Duration.ofMinutes(5)), UUID.randomUUID(), 3L));

    assertThat(store.findById(orderId))
            .contains(new OrderSummaryView(orderId, customerId, 2400L, PLACED_AT));
}

private static OrderSummaryChange placed(UUID orderId, Instant placedAt, UUID customerId, long totalCents) {
    return new OrderSummaryChange(orderId, placedAt, customerId, totalCents, placedAt);
}
```

Through the broker, the test that sends the cancellation first has no
event to send. `appliesAnEventIdOnceEvenWhenItComesBackWithOtherData`,
in the integration test listed under *A source that no feature reads
yet*, is the one of this projection, also when another feature already
reads the source; if the integration test of that source has a method
with that name, name this one after the projection. Leave out of that
listing what belongs to the cancellation.

No other test sees a fact that the listener drops when it maps the
payload, so this one sends a customer id it knows and compares the whole
view, in the place of `isPresent()` for the first order:

```java
send(orderId, orderPlaced(eventId, orderId, customerId));
```

```java
assertThat(orderSummaries.findById(orderId)).contains(
        new OrderSummaryView(orderId, customerId, 2400L, Instant.parse("2026-11-25T10:00:00Z")));
```

### A source that no feature reads yet

The listener of the projection is then the first consumer of the topic,
and maybe of the project: `messaging-consumer` applied with nothing to
consume leaves the pieces of this table out. Write what is missing before
the listener. With Kafka (the pieces for RabbitMQ are at the end of this
section):

| Piece | No feature reads any source yet | A feature already reads another source |
|---|---|---|
| `Destinations` | Create it | Add the two constants of the new topic |
| Dead-letter topic | Its bean | One more bean, with a method name of its own. The error handler does not change: it builds the name from the topic of each record |
| Producer listener, test dependencies, Kafka container | Add them (the producer listener only in older projects) | The dependencies and the container are there. So is the producer listener, except in older projects: add it there, with its test |
| Source topic in the tests | Its bean | One more bean, with a method name of its own |
| `asyncapi.yaml` | The channel, its operation and the `envelope` schema | The channel and its operation, next to the others. Reword an `info.description` that speaks only of the first source |
| Integration test | The class below, whole | One more class, for the new source: the class below without the test of the database and without `transaction`, if the project has that test |

When a feature already reads another source, no existing test changes:
the new listener reads only its own topic.

The topic, the types and the fields come from the producer's contract
(its AsyncAPI document, or what the user states); if you do not have it,
ask for it and stop until you have it.

With Kafka, for the topic `orders.order-events` read by
`shipping-service`:

- **`Destinations`**, in `shared.messaging`. The constants are named
  after the topic without the producer's prefix, and the dead-letter
  topic is `<source topic>.<service>.dlt`, the name that the error
  handler of `MessagingConfiguration` builds (`<service>` is
  `project.name` without a `-service` suffix):

  ```java
  package <base package>.shared.messaging;

  /**
   * Names of the topics this service reads from and of those where it leaves what it cannot process.
   */
  public final class Destinations {

      /** Kafka topic of order events, owned by orders-service. */
      public static final String ORDER_EVENTS = "orders.order-events";

      /** Where this service leaves the order events it cannot process. */
      public static final String ORDER_EVENTS_DEAD_LETTERS = "orders.order-events.shipping.dlt";

      private Destinations() {
      }
  }
  ```

- **The dead-letter topic**, a bean of `MessagingConfiguration`. If that
  class has no `DefaultErrorHandler` bean, `messaging-consumer` was not
  applied completely: stop and tell the user.

  ```java
  @Bean
  NewTopic orderEventsDeadLetters() {
      return TopicBuilder.name(Destinations.ORDER_EVENTS_DEAD_LETTERS).partitions(1).build();
  }
  ```

- **The producer listener**, in a project without a bean of the type
  `ProducerListener` (an older one): the bean `kafkaProducerListener` of
  the same class with its test, from *The contents of a message stay out
  of the log* in [java/messaging.md](java/messaging.md).
- **The test dependencies**: `testcontainers-kafka`, with its container
  in `TestcontainersConfiguration`, as *Containers for the tests* in
  [java/messaging.md](java/messaging.md) shows, and
  `org.awaitility:awaitility` with `test` scope, whose version Spring
  Boot manages.
- **The source topic in the tests**, in `TestcontainersConfiguration`.
  It belongs to the producer, so nobody else creates it there:

  ```java
  @Bean
  NewTopic orderEventsTopic() {
      return TopicBuilder.name(Destinations.ORDER_EVENTS).partitions(1).build();
  }
  ```

  `NewTopic` is `org.apache.kafka.clients.admin.NewTopic` and
  `TopicBuilder` is `org.springframework.kafka.config.TopicBuilder`.
- **The channel** in `asyncapi.yaml`, `orderEvents`, with the topic as
  its `address` and a description that names the consumer group
  (`shipping-service.track-order-summary`) and the dead-letter topic; its
  operation `receiveOrderEvents`, with `action: receive`; and the
  `envelope` schema of [java/messaging.md](java/messaging.md) if the
  document does not have it.
- **The integration test of the source**,
  `OrderEventsConsumingIntegrationTest`, in the base package of the test
  sources. The test through the broker under **Tests** above goes in it,
  with its `inboxRows` and a `CONSUMER` that is
  `"track-order-summary"`. It also has the tests that every source needs:

  ```java
  @SpringBootTest
  @Import(TestcontainersConfiguration.class)
  class OrderEventsConsumingIntegrationTest {

      private static final String CONSUMER = "track-order-summary";
      private static final String ORDER_PLACED = "io.github.corobo.shop.orders.order-placed.v1";
      private static final String ORDER_CANCELLED = "io.github.corobo.shop.orders.order-cancelled.v1";

      @Autowired
      KafkaTemplate<String, String> kafka;

      @Autowired
      ConsumerFactory<String, String> consumers;

      @Autowired
      OrderSummaryStore orderSummaries;

      @Autowired
      JdbcClient jdbc;

      @MockitoSpyBean
      TransactionTemplate transaction;

      @Test
      void appliesAnEventIdOnceEvenWhenItComesBackWithOtherData() {
          var orderId = UUID.randomUUID();
          var repeatedOrderId = UUID.randomUUID();
          var eventId = UUID.randomUUID().toString();
          send(orderId, orderPlaced(eventId, orderId, UUID.randomUUID()));
          // The same id with other data: only the inbox can stop it.
          send(orderId, orderPlaced(eventId, repeatedOrderId, UUID.randomUUID()));
          var laterOrderId = UUID.randomUUID();
          send(laterOrderId, orderPlaced(UUID.randomUUID().toString(), laterOrderId, UUID.randomUUID()));

          await().atMost(Duration.ofSeconds(30)).until(() -> orderSummaries.findById(laterOrderId).isPresent());
          assertThat(orderSummaries.findById(orderId)).isPresent();
          assertThat(orderSummaries.findById(repeatedOrderId)).isEmpty();
          assertThat(inboxRows(eventId, CONSUMER)).isEqualTo(1);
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

      @Test
      void waitsForADatabaseThatCannotBeReached() {
          var unreachable = new CannotCreateTransactionException("No connection");
          // One failure more than the attempts an event gets.
          willThrow(unreachable, unreachable, unreachable, unreachable).willCallRealMethod()
                  .given(transaction).executeWithoutResult(any());
          var orderId = UUID.randomUUID();

          send(orderId, orderPlaced(UUID.randomUUID().toString(), orderId, UUID.randomUUID()));

          await().atMost(Duration.ofSeconds(30)).until(() -> orderSummaries.findById(orderId).isPresent());
      }

      private void send(UUID orderId, String body) {
          kafka.send(Destinations.ORDER_EVENTS, orderId.toString(), body);
      }

      private static String orderPlaced(String eventId, UUID orderId, UUID customerId) {
          return """
                  {"specversion": "1.0", "id": "%s", "source": "/orders-service", "type": "%s",
                   "subject": "%s", "time": "2026-11-25T10:00:00Z", "datacontenttype": "application/json",
                   "data": {"orderId": "%s", "customerId": "%s", "totalCents": 2400, "currency": "EUR"}}
                  """.formatted(eventId, ORDER_PLACED, orderId, orderId, customerId);
      }

      private static String orderCancelled(String eventId, UUID orderId) {
          return """
                  {"specversion": "1.0", "id": "%s", "source": "/orders-service", "type": "%s",
                   "subject": "%s", "time": "2026-11-25T10:05:00Z", "datacontenttype": "application/json",
                   "data": {"orderId": "%s", "reason": "CUSTOMER_REQUEST"}}
                  """.formatted(eventId, ORDER_CANCELLED, orderId, orderId);
      }
  }
  ```

  The sample messages are the producer's full payload, with the fields
  this feature ignores. The dead-letter test is needed once per source,
  and the one of the database once per project: leave it out, with
  `transaction`, if another class has it, or if
  `MessagingConfiguration` does not name
  `CannotCreateTransactionException` (older projects).

  `KafkaTemplate` and `ConsumerFactory` are in
  `org.springframework.kafka.core`, `ConsumerRecord` in
  `org.apache.kafka.clients.consumer`, `TransactionTemplate` in
  `org.springframework.transaction.support`,
  `CannotCreateTransactionException` in
  `org.springframework.transaction`, `MockitoSpyBean` in
  `org.springframework.test.context.bean.override.mockito`, `willThrow`
  in `org.mockito.BDDMockito`, `any` in `org.mockito.ArgumentMatchers`
  and `await` in `org.awaitility.Awaitility`.

The build then has one more `ERROR` line, `Dead letter: …`, which the
dead-letter test causes (none if `MessagingConfiguration` does not log
it: older projects), and another one if the test of the producer
listener was added here.

With RabbitMQ (built on `vertical-slice` with `cqrs`, in a new project
that also publishes with RabbitMQ, all in one go, and cold in another
that does not publish, whose consumer had been applied with nothing to
consume: 41 tests, with a second projection fed by one event type of a
second source, bound with its exact type), for the exchange
`orders.events` and the same feature:

| Piece | With RabbitMQ |
|---|---|
| `Destinations` | Create it if the project has none. Three constants for the feature and its source: the exchange, the queue `<service>.<feature>` and its `.dlq`; and `DEAD_LETTER_EXCHANGE`, once per project |
| `MessagingConfiguration` | Five beans: the source exchange, the queue, its binding, the dead-letter queue and its binding; and the dead-letter exchange, once per project |
| Producer listener | Does not apply |
| `TestcontainersConfiguration` and test dependencies | The RabbitMQ container, with its dependency, and `org.awaitility:awaitility` with `test` scope, if the project lacks them; nothing for the source, because the service declares the exchange itself |
| `asyncapi.yaml` | The channel, with the exchange as its `address` and a description that names the queue, what it is bound with and its dead-letter queue; its operation `receiveOrderEvents`, with `action: receive`; and the `envelope` schema, if the document does not have it |
| Listener | The one above, with the `on` below |
| Integration test | The class above, with the changes below |

In `Destinations`:

```java
/** RabbitMQ exchange of orders-service. */
public static final String ORDER_EVENTS = "orders.events";

/** Queue of the track-order-summary feature, bound to {@link #ORDER_EVENTS}. */
public static final String TRACK_ORDER_SUMMARY_QUEUE = "shipping.track-order-summary";

/** Where messages of {@link #TRACK_ORDER_SUMMARY_QUEUE} go when they cannot be processed. */
public static final String TRACK_ORDER_SUMMARY_DEAD_LETTERS = "shipping.track-order-summary.dlq";

/** Exchange that routes rejected messages to their dead-letter queues. */
public static final String DEAD_LETTER_EXCHANGE = "shipping.dead-letters";
```

In `MessagingConfiguration`:

```java
@Bean
TopicExchange orderEventsExchange() {
    return new TopicExchange(Destinations.ORDER_EVENTS, true, false);
}

@Bean
Queue trackOrderSummaryQueue() {
    return QueueBuilder.durable(Destinations.TRACK_ORDER_SUMMARY_QUEUE)
            .deadLetterExchange(Destinations.DEAD_LETTER_EXCHANGE)
            .deadLetterRoutingKey(Destinations.TRACK_ORDER_SUMMARY_DEAD_LETTERS)
            .build();
}

@Bean
Binding trackOrderSummaryBinding(Queue trackOrderSummaryQueue, TopicExchange orderEventsExchange) {
    return BindingBuilder.bind(trackOrderSummaryQueue).to(orderEventsExchange)
            .with("io.github.corobo.shop.orders.#");
}

@Bean
Queue trackOrderSummaryDeadLetterQueue() {
    return QueueBuilder.durable(Destinations.TRACK_ORDER_SUMMARY_DEAD_LETTERS).build();
}

@Bean
Binding trackOrderSummaryDeadLetterBinding(Queue trackOrderSummaryDeadLetterQueue, DirectExchange deadLetterExchange) {
    return BindingBuilder.bind(trackOrderSummaryDeadLetterQueue).to(deadLetterExchange)
            .with(Destinations.TRACK_ORDER_SUMMARY_DEAD_LETTERS);
}

@Bean
DirectExchange deadLetterExchange() {
    return new DirectExchange(Destinations.DEAD_LETTER_EXCHANGE, true, false);
}
```

The binding is the producer's prefix and `#` for a projection fed by
several event types, and the exact type for one fed by a single one. The
types are in `org.springframework.amqp.core`. In the listener, with
`org.springframework.amqp.core.Message`,
`org.springframework.amqp.rabbit.annotation.RabbitListener` and
`java.nio.charset.StandardCharsets`:

```java
@RabbitListener(queues = Destinations.TRACK_ORDER_SUMMARY_QUEUE)
void on(Message message) {
    handle(new String(message.getBody(), StandardCharsets.UTF_8));
}
```

In the integration test, `RabbitTemplate rabbit` takes the place of
`KafkaTemplate` and `ConsumerFactory`, each `send` passes the event type
in the place of the id (`send(ORDER_PLACED, orderPlaced(…))`), and these
two methods replace those of the same purpose:

```java
@Test
void sendsAnUnreadableMessageToTheDeadLetterQueue() {
    send(ORDER_PLACED, "not an envelope");

    await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
        Message dead = rabbit.receive(Destinations.TRACK_ORDER_SUMMARY_DEAD_LETTERS, 500);
        assertThat(dead).isNotNull();
        assertThat(new String(dead.getBody(), StandardCharsets.UTF_8)).isEqualTo("not an envelope");
    });
}

private void send(String routingKey, String body) {
    rabbit.send(Destinations.ORDER_EVENTS, routingKey, MessageBuilder.withBody(body.getBytes(StandardCharsets.UTF_8))
            .setContentType("application/cloudevents+json")
            .build());
}
```

`RabbitTemplate` is in `org.springframework.amqp.rabbit.core` and
`MessageBuilder` in `org.springframework.amqp.core`. The build then has
two more `WARN` lines for the dead-letter test and three for the one of
the database.

## 7. Base `modular-monolith`

Built with Kafka: cold, a projection in a module whose base is
`layered` and one in a module whose base is `vertical-slice`, each fed
by two event types of a topic the module already read, in copies of
`java-modular-monolith-shop` to which the two modules, their consumer
(section 10 of the consumer's reference) and, by hand, `cqrs` had been
added. In the layered module the same projection was then also fed by
a public event of another module. In another copy, a projection in a
vertical-slice module, fed by one event of a source that the module did
not read yet. **Not built yet:** a module whose base is `hexagonal`,
RabbitMQ, in a layered module a projection fed by a source that the
module does not read yet, a vertical-slice module fed by the events of
another module, and a projection fed only by the events of another
module, in a project without `messaging-consumer`.

Projections are applied module by module: a projection, its table, its
store and its queries belong to one module. Nothing is set up for the
project: the inbox, the reader and the broker configuration are the
ones `messaging-consumer` put in the application's `shared.messaging`.

For each module that gets a projection, follow the section of the
module's base above (4, 5 or 6) with `<base package>.<module>` in place
of `<base package>`, with these differences:

| | `layered` module | `vertical-slice` module |
|---|---|---|
| Table | `<module>_<projection>`, for example `shipping_order_summary`, in the migration and in every statement of the store and of the tests | The same |
| Store | `<base package>.<module>.repository` | `<base package>.<module>.shared.<projection>`: the module's own `shared`, not the application's |
| Listener | The module's listener of the source, in `<base package>.<module>.messaging.listener`; it keeps its `CONSUMER` and its group | A new feature of the module with its own listener: `CONSUMER` is `<module>-<feature>` (`shipping-track-order-summary`) and the group id `"${spring.application.name}." + CONSUMER` |
| `Destinations`, `EventReader`, `Inbox` | Imported from `<base package>.shared.messaging` | The same |
| Rules | Appended to the module's `ArchitectureTest`, with the module's packages in the constants | Appended to the module's `ArchitectureTest` |
| Integration test | One more test in the module's `<Source>EventsConsumingIntegrationTest`, in the module's package of the test sources; it counts the inbox rows of the module's `CONSUMER` | The same; the test already names the consumer of another feature in a constant, so the new test names its own (`"shipping-track-order-summary"`) |

The other tests go in the module's packages of the test sources and
import `DatabaseConfiguration`, or `TestcontainersConfiguration` in a
`@SpringBootTest`, from the base package. The
application has one `asyncapi.yaml`: the description of the channel
names the consumer group of a new feature next to the others, and the
`summary` of each message says what the module's projection keeps of
it.

In a vertical-slice module the existing tests of the module already
count the inbox rows of their own consumer, and recognise their own
dead letter by its consumer group, so they need no change, except the
test of a database that cannot be reached (section 6).

### Fed by the events of another module

Built only in the layered module, after its projection was fed by the
broker.

A projection can also be fed by the public events of another module of
the application (see [java/layouts.md](java/layouts.md)). No broker, no
listener of `messaging-consumer` and no inbox are involved: a class
with a method annotated with `@ApplicationModuleListener` builds the
fact and calls the projector. The public event must carry the time it
happened, which becomes `last_event_at`; if it does not, stop and say
so. Nothing skips a repeated event here, and Spring Modulith may
deliver one again after a restart: the upsert alone leaves the
projection as it was.

In a layered module the base puts the listeners of module events in
`service`; this one goes in its sub-package `service.projection`, next
to the projector, and is package-private. Reword the `package-info.java`
of that package and the Javadoc of the projector, which until now spoke
only of the events of other services. The manifest does not change, and
neither does `asyncapi.yaml`: a module event is not an integration
event.

The times that guard the state then come from two clocks: the event of
the other module carries the time of this application, the events of
the broker the `time` their producer gave them. The status follows the
real order only as far as those clocks agree.
For a module `shipping` that listens to the `orders` module:

```java
package <base package>.shipping.service.projection;

import <base package>.orders.OrderPlaced;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Feeds the order summary with the public events of the orders module.
 */
@Component
class OrderEventsListener {

    private final OrderSummaryProjector orderSummary;

    OrderEventsListener(OrderSummaryProjector orderSummary) {
        this.orderSummary = orderSummary;
    }

    @ApplicationModuleListener
    void on(OrderPlaced event) {
        orderSummary.orderPlaced(new OrderPlacedFact(event.orderId(), event.customerId(), event.totalCents(),
                event.placedAt()));
    }
}
```

The module now depends on the module that publishes the event;
`ModularityTest` fails if that closes a cycle. The projection rules of
section 5 need no change.

Its test publishes the event as the other module does, inside a
transaction, and waits until its listeners have finished. With
`completion-mode: delete`, which `scaffold-project` sets, a publication
is deleted from `event_publication` when its listener completes. Every
listener of the event runs, also the ones of other modules, each on its
own thread: the test publishes the repeated event only after the first
one has been handled, so that a listener of another module that checks
and then inserts does not meet itself. Add a test of the new method to
the projector's test too.

```java
package <base package>.shipping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Publishes the public events of the orders module as that module does, inside a transaction, and checks what
 * the shipping module keeps of them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsProjectionIntegrationTest {

    private static final Instant PLACED_AT = Instant.parse("2026-11-25T10:00:00Z");

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    OrderSummaryProjector projector;

    @Autowired
    OrderSummaryQueryService orderSummaries;

    @Autowired
    JdbcClient jdbc;

    @Test
    void aPlacedOrderStartsItsSummaryOnceEvenWhenTheEventIsPublishedTwice() {
        var orderId = UUID.randomUUID();
        var customerId = UUID.randomUUID();
        publish(new OrderPlaced(orderId, customerId, 2400, PLACED_AT));
        await().atMost(Duration.ofSeconds(30)).until(() -> pendingPublications(orderId) == 0);
        publish(new OrderPlaced(orderId, customerId, 2400, PLACED_AT));
        var laterOrderId = UUID.randomUUID();
        publish(new OrderPlaced(laterOrderId, UUID.randomUUID(), 1200, PLACED_AT));

        await().atMost(Duration.ofSeconds(30)).until(() -> orderSummaries.find(laterOrderId).isPresent()
                && pendingPublications(orderId) == 0);
        assertThat(orderSummaries.find(orderId))
                .contains(new OrderSummaryView(orderId, customerId, 2400L, PLACED_AT, "PENDING"));
        assertThat(jdbc.sql("select count(*) from shipping_order_summary where order_id = :id")
                .param("id", orderId).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void aPlacementThatArrivesAfterTheCancellationDoesNotMoveTheStatusBack() {
        var orderId = UUID.randomUUID();
        projector.orderCancelled(new OrderCancelledFact(orderId, PLACED_AT.plus(Duration.ofMinutes(5))));
        publish(new OrderPlaced(orderId, UUID.randomUUID(), 2400, PLACED_AT));

        await().atMost(Duration.ofSeconds(30)).until(() -> pendingPublications(orderId) == 0);
        assertThat(orderSummaries.find(orderId)).get().satisfies(summary -> {
            assertThat(summary.status()).isEqualTo("CANCELLED");
            assertThat(summary.totalCents()).isEqualTo(2400L);
        });
    }

    private void publish(OrderPlaced event) {
        transaction.executeWithoutResult(status -> {
            events.publishEvent(event);
            assertThat(pendingPublications(event.orderId())).isPositive();
        });
    }

    /**
     * Publications of the event that some listener, of any module, has not completed yet. A completed one is
     * deleted.
     */
    private long pendingPublications(UUID orderId) {
        return jdbc.sql("select count(*) from event_publication where serialized_event like :event")
                .param("event", "%" + orderId + "%").query(Long.class).single();
    }
}
```

The publication is stored in the transaction that publishes the event,
so `publish` finds it there; that also proves that `pendingPublications`
finds the event. Give the event values that the listeners of the other
modules accept (look for the methods that take the event type). When
the event contributes no fact, the second test asserts the status and
the facts the earlier change had set.

## 8. Build

```bash
./mvnw -B verify
```

Expected: the build passes; the tests show that duplicates and
out-of-order events leave the projection in the state of the newest
event.

## Without Python

Only the manifest steps use Python; follow [manifest.md](manifest.md) to
validate and record the add-on by hand.
