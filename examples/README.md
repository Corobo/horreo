# Examples

Projects generated with the horreo skills, following each skill literally
as another agent would. Every example carries its `horreo.toml` and is
built in CI with `./mvnw -B verify`.

They share one domain, a small shop, so the same concepts can be compared
across architectures.

| Example | Base | Add-ons |
|---|---|---|
| [java-layered-catalog](java-layered-catalog) | `layered` | none yet |
| [java-hexagonal-orders](java-hexagonal-orders) | `hexagonal` (ports and adapters) | none yet |

Add-ons are applied to these projects as their skills are released, with
the same `add-*` skills a user would run.

## Building an example

Requires JDK 25.

```bash
cd examples/java-hexagonal-orders
./mvnw verify
```
