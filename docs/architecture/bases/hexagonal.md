# Base `hexagonal`

The domain and the use cases are isolated from every framework behind
ports; adapters implement those ports for HTTP, messaging and the
database. For services with real business rules (the `ddd-service` and
`event-driven-service` presets).

```mermaid
flowchart LR
    subgraph inbound["Inbound adapters"]
        in_rest["rest"]
        in_scheduling["scheduling"]
    end
    ports_in["Inbound ports"]
    use_cases["Use cases"]
    domain["Domain"]
    ports_out["Outbound ports"]
    subgraph outbound["Outbound adapters"]
        out_messaging["messaging"]
        out_persistence["persistence"]
    end
    inbound --> ports_in
    use_cases -- implements --> ports_in
    use_cases --> ports_out
    use_cases --> domain
    ports_in --> domain
    ports_out --> domain
    outbound -- implements --> ports_out
```

Drawn by `horreo_diagram.py` from
[java-hexagonal-orders](../../../examples/java-hexagonal-orders).
Arrows point the way dependencies may go: always inwards.

## Naming variants

Clean and onion architecture are the same rule with other names. The
manifest's `naming` picks the packages:

| Role | `ports-and-adapters` | `clean` | `onion` |
|---|---|---|---|
| Domain | `domain` | `entity` | `core.domain` |
| Inbound ports | `application.port.in` | `usecase.boundary.in` | `core.application.api` |
| Outbound ports | `application.port.out` | `usecase.boundary.out` | `core.application.spi` |
| Use cases | `application.usecase` | `usecase.interactor` | `core.application.service` |
| Inbound adapters | `infrastructure.adapter.in` | `adapter.in` | `infrastructure.in` |
| Outbound adapters | `infrastructure.adapter.out` | `adapter.out` | `infrastructure.out` |
| Configuration | `infrastructure.config` | `framework.config` | `infrastructure.config` |

`java-clean-billing` uses `clean`; the other hexagonal examples use
`ports-and-adapters`. `onion` is rendered by the same templates but has
no example.

## Calls to other services

`generate-http-client` writes each one as an outbound port in the
project's words and an adapter in `<outbound adapters>.http`, the one
place outside the inbound adapter where Spring's HTTP client may be used
([ADR 0032](../../adr/0032-calls-to-other-services-are-a-generated-adapter.md)).
With `auth`, a client may send the token of the caller. It asks for it
through an interface of its own package, and the configuration package
reads it from Spring Security
([ADR 0035](../../adr/0035-the-token-of-the-caller-is-forwarded-by-the-client-that-needs-it.md)).

## A framework-free core

Use cases are plain classes: no `@Service`, no `@Transactional`. The
configuration package registers them as beans and gives each one its
transaction boundary, so the application ring imports nothing but the
JDK and the domain
([ADR 0005](../../adr/0005-wiring-and-transactions-outside-application.md),
which also records the pragmatic alternative).

## Rules in `ArchitectureTest`

- The domain depends only on itself and the JDK.
- The application ring depends only on itself, the domain and the JDK.
- Adapters call ports, never use case classes.
- Inbound and outbound adapters do not depend on each other.

## More

- Layout in full: [java/layouts.md](../../../shared/references/java/layouts.md)
- Examples: [java-hexagonal-orders](../../../examples/java-hexagonal-orders),
  [java-hexagonal-shipping](../../../examples/java-hexagonal-shipping),
  [java-clean-billing](../../../examples/java-clean-billing) (`clean` naming),
  [java-hexagonal-checkout](../../../examples/java-hexagonal-checkout) (event sourcing and a saga)
- DDD and event-driven are styles built on this base, not bases of their
  own: [ADR 0009](../../adr/0009-ddd-and-event-driven-as-styles.md)
