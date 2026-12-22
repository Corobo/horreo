# Base `layered`

Code split by technical layer over a shared model. The simplest base,
for data-centric services where the model maps closely to the tables
(the `crud-service` preset).

```mermaid
flowchart TB
    controller["controller"]
    service["service"]
    repository["repository"]
    model["model"]
    controller --> service
    service --> repository
    repository --> model
    service --> model
```

Drawn by `horreo_diagram.py` from
[java-layered-catalog](../../../examples/java-layered-catalog). Arrows
mean "depends on".

| Package | Holds |
|---|---|
| `controller` | HTTP endpoints (created by `rest-api`) |
| `service` | Business logic and transaction boundaries |
| `repository` | Data access |
| `client` | Calls to other services over HTTP (created by `generate-http-client`) |
| `model` | Entities and value types |
| `dto` | Request and response types (created by `rest-api`) |
| `config` | Framework configuration |
| `exception` | Application exceptions |

## Rules in `ArchitectureTest`

- Each layer is used only by the layer above it: controllers never use
  repositories.
- `model` depends on no other layer.
- Repositories do not use DTOs.

## How the add-ons fit

Add-ons split the layers or add packages beside them: `cqrs` splits
`service` into `service.command` and `service.query`, projections go to
`service.projection`, messaging to `messaging` (with listeners in
`messaging.listener`) and jobs to `scheduling`. Listeners and jobs call
a service and never a repository. Each add-on page says where
its pieces go.

## More

- Layout in full: [java/layouts.md](../../../shared/references/java/layouts.md)
- Built by: [scaffold-project](../../../plugins/horreo/skills/scaffold-project)
- How to pick a base: [choosing.md](../../../shared/references/choosing.md)
