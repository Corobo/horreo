# catalog-service

The product catalog of the shop, built on the `layered` base with the
`persistence` and `rest-api` add-ons. Every piece was produced by
following the horreo skills; the product model and service were written
by hand, before the generator skills existed.

| Piece | Where |
|---|---|
| Manifest | [`horreo.toml`](horreo.toml) |
| HTTP contract | [`src/main/resources/openapi.yaml`](src/main/resources/openapi.yaml) |
| Controllers and problem details | `controller` |
| Business logic and transactions | `service` |
| JPA entities and repositories | `model`, `repository` |
| Migrations | `src/main/resources/db/migration` |
| Architecture rules | `src/test/java/.../ArchitectureTest.java` |

## Build and test

Requires JDK 25 and a container runtime for the integration tests. Maven
is provided by the wrapper.

```bash
./mvnw verify
```

## Run

Starts the service with PostgreSQL in a container:

```bash
./mvnw spring-boot:test-run
```

```bash
curl -i -X POST localhost:8080/products -H 'Content-Type: application/json' -d '{"name":"Mug","priceCents":1200}'
```
