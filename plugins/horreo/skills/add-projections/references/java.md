# Projections for Java projects

Read models in PostgreSQL, written with one atomic upsert per event and
read through query ports or services. The events arrive through the
listener of `messaging-consumer`, which already deduplicates them with its
inbox. Read [java/messaging.md](java/messaging.md) for the envelope and
names, and [java/migrations.md](java/migrations.md) for migrations.

`<base package>` is `project.base-package` and `<base package path>` the
same with `/` instead of `.`.

## Before you start

Run the build and make sure it passes:

```bash
./mvnw -B verify
```

## How order and duplicates are handled

- **Duplicates** never reach the projection: the listener's inbox skips
  an event id it has already processed.
- **Out of order.** Each row keeps `last_event_at`, the `time` of the
  newest event applied to it. One SQL statement applies an event:
  - facts carried by the event fill their columns whatever the order
    (`coalesce` keeps a value already there);
  - state columns change only if the event is newer than
    `last_event_at`;
  - `last_event_at` becomes the newest of both.
- An event can arrive before the row exists (a cancellation before the
  placement): the statement inserts the row with what it knows, and fact
  columns are nullable for that reason.

The event `time` is the producer's clock; events of one aggregate come
from one producer, so they are comparable. Two events with exactly the
same time keep the state of the one applied first.

## When there are no projections yet

On a new project, create only the packages of the base section with
their `package-info.java` files and the architecture rules. The first
projection is added later with this reference's sections 1 to 3.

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
projection port, inside the same transaction as the inbox. An event may
feed a projection and trigger a command: call both in the same `case`.
Add the payload records of new events next to the existing ones, add to
existing payload records the fields the projection needs (only fields the
producer's contract has), and bind the new types if the subscription does
not already cover them.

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

**Tests.**

- The projector, with an in-memory store that records the changes.
- The adapter, with `@DataJpaTest` (or `@JdbcTest`) and the container
  database: apply the cancellation before the placement, then the
  placement again, and check the row is cancelled with the facts filled
  in.
- Through the broker, in the consumer's integration test: publish the
  events out of order and query the projection port.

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

| Piece | Package |
|---|---|
| Projection services (the projector), changes and facts | `<base package>.service.projection` |
| Query services and views | `<base package>.service.query` |
| Store and read queries | `<base package>.repository` (a class using `JdbcClient`) |

The listener calls the projection service; the query services read
through the repository class. Projection services are `@Service` classes
whose methods are `@Transactional`.

### Architecture rules for `layered`

Append to `ArchitectureTest`, with a constant
`PROJECTION_SERVICES = "<base package>.service.projection.."`:

```java
@ArchTest
static final ArchRule command_services_do_not_depend_on_projections =
        noClasses().that().resideInAPackage(COMMAND_SERVICES)
                .should().dependOnClassesThat().resideInAPackage(PROJECTION_SERVICES)
                .allowEmptyShould(true);
```

## 6. Base `vertical-slice`

**Not built yet.** The pieces are the ones built on the other bases; only
their packages and names are specific to this base.

A projection is written by one feature and read by others, so its table
access is shared:

| Piece | Package |
|---|---|
| Store with the upsert and the read queries (a class using `JdbcClient`), the change record and the views | `<base package>.shared.<projection>`, for example `shared.ordersummary` |
| The feature that keeps the projection up to date: `<Feature>Listener` and `<Feature>Projector` | `<base package>.features.<feature>`, for example `features.trackordersummary` |
| Each query over the projection | Its own feature, with a query handler |

One feature keeps one projection: its listener has one `case` per event
type that feeds it, and calls the projector inside the inbox
transaction. The projector is the handler of section 3 as a `@Component`
whose methods are `@Transactional`; it is named `…Projector`, not
`…Handler`, so that the `cqrs` rule about handlers does not apply to it.
Its facts are records in the same feature.

The listener follows the `vertical-slice` section of the consumer's
reference: its own consumer name and its own consumer group or queue.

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

## 7. Base `modular-monolith`

**Not built yet,** neither fed by a broker nor by module events.

Projections are applied module by module: a projection, its table and
its queries belong to one module. Nothing is set up for the project.

For each module that gets a projection, follow the section of the
module's base above with `<base package>.<module>` in place of
`<base package>`, name the table with the module prefix, and append the
rules to that module's `ArchitectureTest`.

A projection can also be fed by the public events of **another module**
instead of a broker. Then there is no listener of `messaging-consumer`
and no inbox: an inbound method annotated with
`@ApplicationModuleListener` builds the fact and calls the projection
port or service. The public event must carry the time it happened, which
becomes `last_event_at`. Spring Modulith may deliver an event again
after a restart; the upsert already tolerates that.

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
