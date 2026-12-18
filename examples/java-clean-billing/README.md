# billing-service

Invoices of the shop, built on the `hexagonal` base with the `clean`
naming and the `persistence` and `rest-api` add-ons. Everything,
including the domain model, the use cases and the endpoints, was
produced by an agent that had only copies of the horreo skill folders
and one request, applied cold: `scaffold-project`, then
`generate-aggregate`, `generate-use-case` and `generate-endpoint` twice
each, and `generate-tests` to check the coverage.

| Piece | Where |
|---|---|
| Manifest | [`horreo.toml`](horreo.toml) |
| Aggregate and value objects | `entity` |
| Inbound and outbound ports | `usecase.boundary.in`, `usecase.boundary.out` |
| Use cases | `usecase.interactor` |
| HTTP contract | [`src/main/resources/openapi.yaml`](src/main/resources/openapi.yaml) |
| REST and persistence adapters | `adapter.in.rest`, `adapter.out.persistence` |
| Wiring and transaction boundaries | `framework.config` |
| Architecture rules | `src/test/java/.../ArchitectureTest.java` |

The packages are those of `ports-and-adapters` under other names; the
dependency rule, the architecture test and the wiring are the same.

What the service does:

1. `POST /invoices` issues an invoice for a customer and an amount in
   minor units with its ISO 4217 currency. It answers `201` with the
   invoice id and a `Location` header.
2. `POST /invoices/{id}/payment` pays an issued invoice: `204`, `404` for
   an unknown invoice, `409` for one already paid.

## Build and test

Requires JDK 25 and a container runtime (the tests start PostgreSQL).
Maven is provided by the wrapper.

```bash
./mvnw verify
```

## Run

Starts the service with PostgreSQL in a container:

```bash
./mvnw spring-boot:test-run
```
