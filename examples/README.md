# Examples

Projects generated with the horreo skills, following each skill literally
as another agent would. Every example carries its `horreo.toml` and is
built in CI with `./mvnw -B verify`, Testcontainers included.

They share one domain, a small shop, so the same concepts can be compared
across architectures. In the first five the domain code (models, ports
and use cases) was written by hand following the conventions, before
the generator skills existed; everything else comes from the skills.
`java-clean-billing` and `java-hexagonal-checkout` came later and were
built entirely by an agent that had only copies of the skill folders,
generators included. The generators were
later checked on scratch copies of these examples, which are not
committed.

| Example | Base | Add-ons |
|---|---|---|
| [java-layered-catalog](java-layered-catalog) | `layered` | `persistence`, `rest-api` |
| [java-hexagonal-orders](java-hexagonal-orders) | `hexagonal` (ports and adapters) | `cqrs`, `persistence`, `rest-api`, `messaging-publisher` (Kafka, outbox), `scheduled-jobs` |
| [java-hexagonal-shipping](java-hexagonal-shipping) | `hexagonal` (ports and adapters) | `cqrs`, `persistence`, `messaging-consumer` (RabbitMQ, inbox), `projections` |
| [java-vertical-slice-inventory](java-vertical-slice-inventory) | `vertical-slice` | `persistence`, `rest-api`, `messaging-consumer` (Kafka, inbox) |
| [java-clean-billing](java-clean-billing) | `hexagonal` (clean) | `persistence`, `rest-api` |
| [java-hexagonal-checkout](java-hexagonal-checkout) | `hexagonal` (ports and adapters) | `cqrs`, `persistence`, `rest-api`, `messaging-publisher` and `messaging-consumer` (Kafka), `event-sourcing`, `saga` |
| [java-modular-monolith-shop](java-modular-monolith-shop) | `modular-monolith` (orders, inventory and payments modules, each hexagonal) | `persistence`, `rest-api`, `auth` (Keycloak), `observability`; plus a `Dockerfile`, `compose.yaml` and a CI workflow |

The orders service publishes to Kafka and the shipping service consumes
from RabbitMQ on purpose: together they exercise both brokers with the
same envelope. The inventory service consumes the events of the orders
service from Kafka. The services are not wired to each other; each
example builds and tests on its own.

The modular monolith holds orders, inventory and payments in one
deployable, to show the same contexts as modules instead of services. It
is also the example for the delivery skills: its image, its local
environment (PostgreSQL, Keycloak and an OpenTelemetry collector) and its
workflow come from `add-container-setup` and `add-github-actions`.

`java-hexagonal-checkout` is the example of the experimental add-ons,
`event-sourcing` and `saga`. Like the billing service, it was built
entirely by an agent from copies of the skills: a `Checkout` aggregate
stored as events, and a fulfilment saga that reserves stock and charges
the payment, releasing the stock and cancelling the checkout when a
step fails.

## Building an example

Requires JDK 25 and a container runtime for the integration tests.

```bash
cd examples/java-hexagonal-orders
./mvnw verify
```
