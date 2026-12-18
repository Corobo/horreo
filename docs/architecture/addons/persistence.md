# Add-on `persistence`

PostgreSQL through Spring Data JPA, every schema change as a versioned
Flyway migration, and integration tests against a real PostgreSQL in a
container. Hibernate validates the schema against the model at start-up
(`ddl-auto: validate`); it never creates tables.

```mermaid
flowchart LR
    code["Service or<br/>use case"]
    repo["Repository<br/>(Spring Data JPA)"]
    db[("PostgreSQL")]
    flyway["Flyway<br/>db/migration/V*.sql"]
    test["Integration tests"]
    container[["PostgreSQL<br/>Testcontainers"]]
    code --> repo --> db
    flyway -- "migrates at start-up" --> db
    test -. "run against" .-> container
```

The same migrations run in the tests, so a test passes only if the
schema the migrations build matches the model.

## Where it lives

| Base | Repositories and mapping |
|---|---|
| `hexagonal` | The persistence adapter implements the outbound repository ports, with JPA entities of its own: the domain never sees JPA |
| `layered` | `repository`, over the entities in `model` |
| `vertical-slice` | The repositories of each feature, or of `shared.<concept>` when several features use them |
| `modular-monolith` | As the base of each module; tables carry the module name as a prefix and share one migration history |

Migrations are always in `src/main/resources/db/migration`. In a
hexagonal project the configuration package gives each use case its
transaction ([ADR 0005](../../adr/0005-wiring-and-transactions-outside-application.md)).

Rules appended to `ArchitectureTest` keep JPA in the persistence
adapter (hexagonal) or in the model and repositories (layered), and
Spring Data in the repositories.

## More

- Skill: [add-persistence](../../../plugins/horreo/skills/add-persistence)
- Migration rules: [java/migrations.md](../../../shared/references/java/migrations.md)
- Examples: all seven in [examples/](../../../examples)
