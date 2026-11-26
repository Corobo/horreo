# Base `modular-monolith`

One deployable split into modules whose boundaries are verified on every
build with Spring Modulith. Each module is a small project of its own
base: `layered`, `hexagonal` or `vertical-slice`
([ADR 0010](../../adr/0010-modules-are-small-projects.md)).

```mermaid
flowchart LR
    module_orders["orders<br/>hexagonal"]
    module_inventory["inventory<br/>hexagonal"]
    module_payments["payments<br/>hexagonal"]
    shared[("shared")]
    module_orders --> module_inventory
    module_orders --> shared
    module_inventory --> shared
    module_payments --> module_orders
    module_payments --> shared
```

Drawn by `horreo_diagram.py` from
[java-modular-monolith-shop](../../../examples/java-modular-monolith-shop):
orders calls inventory's public interface; payments listens to the
event orders publishes.

| Package | Holds |
|---|---|
| `<module>` | The module's public API: interfaces and event records, with JDK types only |
| `<module>.…` | The module's internals, laid out as its base says |
| `shared` | Configuration and technical building blocks used by every module; no business logic |

## How modules talk

| Way | Provider | User |
|---|---|---|
| Call | An interface in the module package, implemented inside the module | Injects the interface |
| Event | A record in the module package, published with `ApplicationEventPublisher` | A method with `@ApplicationModuleListener`, run after the publisher's commit |

With `persistence`, event publications are stored in the same
transaction (Spring Modulith's event publication registry) and delivered
again after a restart if they did not complete. In a hexagonal module
only adapters see other modules; the domain and the use cases talk to
their own ports.

Add-ons stay project-wide in the manifest; their skills ask which
modules to apply to. Pieces that act on one table, such as the outbox
relay, live once in `shared`.

## Rules

- `ModularityTest` runs `ApplicationModules.verify()`: no cycles between
  modules, and no use of anything outside another module's package.
- Each module has its own `ArchitectureTest` with the rules of its base.

## More

- Layout in full: [java/layouts.md](../../../shared/references/java/layouts.md)
- Built by: [scaffold-project](../../../plugins/horreo/skills/scaffold-project)
