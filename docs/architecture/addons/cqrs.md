# Add-on `cqrs`

Commands change state through the domain model; queries only read and
return read models shaped for the caller. Queries may skip the domain
and read the stored state directly, so reads do not pay for the write
model.

```mermaid
flowchart LR
    caller(["Caller"])
    subgraph write["Command side"]
        command["PlaceOrder<br/>command handler"]
        aggregate["Order<br/>aggregate"]
    end
    subgraph read["Query side"]
        query["GetOrder<br/>query handler"]
        view["OrderView<br/>read model"]
    end
    db[("Database")]
    caller -- command --> command
    command --> aggregate
    aggregate -- save --> db
    caller -- query --> query
    query -- read-only --> db
    query --> view
```

- A command is named as a verb (`PlaceOrder`), takes a `…Command`
  record and returns nothing or the id it created, or a small result of
  its own when the caller needs to know what it did.
- A query is named as a question (`GetOrder`), returns `…View` records
  built from JDK types, never an aggregate, and runs in a read-only
  transaction.

## Where it lives

| Base | Commands | Queries |
|---|---|---|
| `hexagonal` | `command` sub-packages of the inbound ports and use cases | `query` sub-packages of the inbound ports and use cases, with a read port |
| `layered` | `service.command` | `service.query` |
| `vertical-slice` | Handlers named `…CommandHandler` | Handlers named `…QueryHandler` |
| `modular-monolith` | As the base of each module | As the base of each module |

Rules appended to `ArchitectureTest` keep the two sides apart: command
handlers do not depend on the query side and the other way round, and
query ports expose only views and JDK types.

## More

- Skill: [add-cqrs](../../../plugins/horreo/skills/add-cqrs)
- Examples: [java-hexagonal-orders](../../../examples/java-hexagonal-orders),
  [java-hexagonal-shipping](../../../examples/java-hexagonal-shipping),
  [java-hexagonal-checkout](../../../examples/java-hexagonal-checkout)
