# shop

Orders, inventory and payments of the shop in one deployable, built on
the `modular-monolith` base with the `persistence` and `rest-api`
add-ons. Each module is internally hexagonal. The domain model, ports,
use cases and the code that connects the modules were written by hand;
everything else was produced by following the horreo skills.

| Piece | Where |
|---|---|
| Manifest, with the three `[[modules]]` | [`horreo.toml`](horreo.toml) |
| Public API of each module | The module's own package: `orders.OrderPlaced`, `inventory.Inventory` |
| Internals of each module | `<module>.domain`, `<module>.application`, `<module>.infrastructure` |
| HTTP contract of each module | [`src/main/resources/openapi/`](src/main/resources/openapi) |
| What belongs to no module | `shared`: clock, transaction helper, errors nobody claims |
| Boundaries between modules | `src/test/java/.../ModularityTest.java` (Spring Modulith) |
| Rules inside each module | `src/test/java/.../<module>/ArchitectureTest.java` (ArchUnit) |

The modules use each other in the two ways the base allows:

```mermaid
flowchart LR
    orders -- "calls inventory.Inventory" --> inventory
    payments -- "listens to orders.OrderPlaced" --> orders
```

What happens when an order is placed:

1. `POST /orders` reaches the orders module, whose use case asks the
   outbound port `StockReservations` to reserve the stock. Its adapter
   calls `Inventory`, the public interface of the inventory module,
   inside the same transaction. Without stock the order is rejected with
   a 409 and nothing is stored.
2. The order is saved and the port `OrderEvents` publishes
   `orders.OrderPlaced`. Spring Modulith stores the publication in the
   `event_publication` table in that same transaction.
3. After the commit, the payments module receives the event in a
   transaction of its own and requests the payment. The publication is
   deleted when that succeeds; one that did not complete stays in the
   table, and the application is configured to deliver it again when it
   restarts.

The domain and the application ring of a module never see another
module: only adapters do. `ModularityTest` fails if a module uses
anything outside another module's public package, or if the
dependencies between modules form a cycle.

Each table belongs to one module and carries its name as a prefix
(`orders_order`, `inventory_stock_item`, `payments_payment`).

## Build and test

Requires JDK 25 and a container runtime (the tests start PostgreSQL).
Maven is provided by the wrapper.

```bash
./mvnw verify
```

## Run

Starts the application with PostgreSQL in a container:

```bash
./mvnw spring-boot:test-run
```
