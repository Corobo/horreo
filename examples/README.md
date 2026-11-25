# Examples

Projects generated with the horreo skills, following each skill literally
as another agent would. Every example carries its `horreo.toml` and is
built in CI with `./mvnw -B verify`, Testcontainers included.

They share one domain, a small shop, so the same concepts can be compared
across architectures. The domain code (models, ports and use cases) was
written by hand following the conventions, as the generator skills will
write it; everything else comes from the skills.

| Example | Base | Add-ons |
|---|---|---|
| [java-layered-catalog](java-layered-catalog) | `layered` | `persistence`, `rest-api` |
| [java-hexagonal-orders](java-hexagonal-orders) | `hexagonal` (ports and adapters) | `cqrs`, `persistence`, `rest-api`, `messaging-publisher` (Kafka, outbox), `scheduled-jobs` |
| [java-hexagonal-shipping](java-hexagonal-shipping) | `hexagonal` (ports and adapters) | `cqrs`, `persistence`, `messaging-consumer` (RabbitMQ, inbox), `projections` |

The orders service publishes to Kafka and the shipping service consumes
from RabbitMQ on purpose: together they exercise both brokers with the
same envelope. They are not wired to each other.

## Building an example

Requires JDK 25 and a container runtime for the integration tests.

```bash
cd examples/java-hexagonal-orders
./mvnw verify
```
