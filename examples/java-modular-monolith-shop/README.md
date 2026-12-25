# shop

Orders, inventory and payments of the shop in one deployable, built on
the `modular-monolith` base with the `persistence`, `rest-api`, `auth`
and `observability` add-ons, an image and a local environment from
`add-container-setup`, and CI from `add-github-actions`. Each module is internally hexagonal. The domain model, ports,
use cases and the code that connects the modules were written by hand;
everything else was produced by following the horreo skills.

| Piece | Where |
|---|---|
| Manifest, with the three `[[modules]]` | [`horreo.toml`](horreo.toml) |
| Public API of each module | The module's own package: `orders.OrderPlaced`, `inventory.Inventory` |
| Internals of each module | `<module>.domain`, `<module>.application`, `<module>.infrastructure` |
| HTTP contract of each module | [`src/main/resources/openapi/`](src/main/resources/openapi) |
| What belongs to no module | `shared`: clock, transaction helper, errors nobody claims, security, observability |
| Security of the API | `shared.security`, and `@PreAuthorize` on the controller methods that need a role |
| Local realm (users, roles, client) | [`src/test/resources/keycloak/`](src/test/resources/keycloak) |
| Image and local environment | [`Dockerfile`](Dockerfile), [`compose.yaml`](compose.yaml), [`compose/`](compose) |
| CI that a project of its own would run | [`.github/workflows/ci.yml`](.github/workflows/ci.yml) |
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

## Security

Every request needs a JWT issued by Keycloak for this service, with
`shop` in its `aud` claim (`AUTH_AUDIENCE`); recording a stock count also
needs the `inventory-manager` role. Missing or invalid tokens are answered
401, missing roles 403, and a token that cannot be checked because the
keys of Keycloak cannot be read 503, all as problem details. The health
probes are public.

The realm in `src/test/resources/keycloak/` is for local use only: the
users `user` and `inventory-manager` have their username as password.
The web tests use mocked JWTs; `ApiSecurityIntegrationTest` and
`ShopApiIntegrationTest` get real tokens from Keycloak in a container.

## Observability

Traces and metrics are exported over OTLP to `OTLP_ENDPOINT`
(`http://localhost:4318` by default), logs are JSON lines with the trace
id of the request, and the actuator serves
`/actuator/health/liveness` and `/actuator/health/readiness`.

## Build and test

Requires JDK 25 and a container runtime (the tests start PostgreSQL and
Keycloak). Maven is provided by the wrapper.

```bash
./mvnw verify
```

## Run

Everything in containers: the application, PostgreSQL, Keycloak and an
OpenTelemetry collector.

```bash
docker compose up --build --wait
```

Get a token and call the API:

```bash
TOKEN=$(curl -s http://localhost:8180/realms/shop/protocol/openid-connect/token -d grant_type=password -d client_id=shop-cli -d username=inventory-manager -d password=inventory-manager | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')
```

```bash
curl -s -X PUT -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"onHand": 5}' http://localhost:8080/stock/MUG-1
```

`docker compose logs otel-collector` shows the traces arriving.
`docker compose down -v` stops everything.

Or from the build, with PostgreSQL and Keycloak in containers started by
the tests' configuration:

```bash
./mvnw spring-boot:test-run
```
