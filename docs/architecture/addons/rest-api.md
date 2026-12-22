# Add-on `rest-api`

The HTTP API is written first, as an OpenAPI 3.0 document. The build
generates one Java interface per tag from it, and the code implements
those interfaces, so a controller that forgets an operation does not
compile. The errors the API expects are RFC 9457 problem details
(`ProblemDetail`).

```mermaid
flowchart LR
    contract["openapi.yaml<br/>(the contract)"]
    generator["OpenAPI Generator<br/>at build time"]
    api["OrdersApi<br/>generated interface"]
    controller["Controller or endpoint<br/>implements it"]
    usecase["Use case or service"]
    errors["ProblemDetailsHandler<br/>RFC 9457 errors"]
    contract --> generator --> api
    controller -- implements --> api
    controller --> usecase
    controller -. exceptions .-> errors
```

Only interfaces and records are generated, with no extra runtime
libraries. Web tests check each operation in isolation; an end-to-end
test calls the running application.

## Where it lives

| Base | Generated types | Implementations | Errors |
|---|---|---|---|
| `hexagonal` | `<inbound adapters>.rest.api` and `.rest.model` | Controllers in `<inbound adapters>.rest` | `ProblemDetailsHandler` in `<inbound adapters>.rest` |
| `layered` | `controller.api` and `dto` | `controller` | `ProblemDetailsHandler` in `controller` |
| `vertical-slice` | `shared.api`, one interface per feature (one tag per operation) | `<Feature>Endpoint` in each feature | `shared.web` |
| `modular-monolith` | One contract per module under `openapi/` | As the base of each module | One handler per module, plus `shared.web` for errors no module claims |

The contract is in `src/main/resources/openapi.yaml` (one file per
module in a modular monolith). Rules appended to `ArchitectureTest`
keep Spring Web and the HTTP model inside the REST adapter, the
controllers or the endpoints. The one exception is Spring's HTTP client
in the classes that [generate-http-client](../../../plugins/horreo/skills/generate-http-client)
writes to call other services.

## More

- Skill: [add-rest-api](../../../plugins/horreo/skills/add-rest-api);
  new operations come from [generate-endpoint](../../../plugins/horreo/skills/generate-endpoint)
- Examples: [java-layered-catalog](../../../examples/java-layered-catalog),
  [java-hexagonal-orders](../../../examples/java-hexagonal-orders),
  [java-vertical-slice-inventory](../../../examples/java-vertical-slice-inventory),
  [java-clean-billing](../../../examples/java-clean-billing),
  [java-hexagonal-checkout](../../../examples/java-hexagonal-checkout),
  [java-modular-monolith-shop](../../../examples/java-modular-monolith-shop)
