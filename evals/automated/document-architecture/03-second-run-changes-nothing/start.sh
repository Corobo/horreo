#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/../../fixtures/example.sh" java-layered-catalog
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
skill="$here/../../../../plugins/horreo/skills/document-architecture"
mkdir -p docs/adr
record() {  # record <number> <slug> <marker> <title>, body on stdin
  { printf '# %s. %s\n\n<!-- horreo:decision %s -->\n\nStatus: accepted\nDate: 2026-11-30\n\n' "$1" "$4" "$3"; cat; } > "docs/adr/$1-$2.md"
}
record 0001 organise-the-code-in-layers base=layered "Organise the code in layers" <<'EOF'
## Context

The catalog is a small service around one concept, the product, with a
handful of operations that all read and write the same table.

## Decision

Controllers, services, repositories and the model live in separate
packages (`controller`, `service`, `repository`, `model`). Each layer
calls only the one below it. ArchUnit checks it in `ArchitectureTest`
on every build.

## Consequences

- Anyone who knows Spring finds their way around at once.
- Business rules sit in `service` next to transaction handling.
- A rule that spans several concepts has no obvious home yet.
EOF
record 0002 store-data-in-postgresql-with-flyway-migrations addon=persistence "Store data in PostgreSQL with Flyway migrations" <<'EOF'
## Context

Products must survive restarts and be queried by id.

## Decision

Products are stored in PostgreSQL through Spring Data JPA. Every schema
change is a versioned Flyway migration in
`src/main/resources/db/migration`, and the integration tests run against
a real PostgreSQL in a container.

## Consequences

- The schema has a history that is reviewed like code.
- The tests need a container runtime.
EOF
record 0003 define-the-http-api-contract-first addon=rest-api "Define the HTTP API contract first" <<'EOF'
## Context

The shop's front end and other services create products and change
their prices over HTTP.

## Decision

The API is written first as an OpenAPI document,
`src/main/resources/openapi.yaml`. The controller implements the
interfaces generated from it, and errors are RFC 9457 problem details.

## Consequences

- Clients can be generated from the same contract.
- A change to the API starts in the contract, not in the controller.
EOF
{
  cat <<'EOF'

<!-- horreo:architecture:start -->
## Architecture

Code is split by technical layer: `controller` receives HTTP requests,
`service` holds the business logic and transaction boundaries,
`repository` accesses data and `model` holds the entities. Each layer
only calls the one below it. The catalog team walks new joiners through
these four packages on their first day.

```mermaid
EOF
  python3 "$skill/scripts/horreo_diagram.py"
  cat <<'EOF'
```

Arrows point the way dependencies may go. `ArchitectureTest` checks the
rules on every build.

| Capability | What it adds | Where it lives |
|---|---|---|
| `persistence` | PostgreSQL through Spring Data JPA, schema in Flyway migrations, integration tests against a PostgreSQL container | Migrations in `src/main/resources/db/migration`; the `repository` package |
| `rest-api` | HTTP API defined first in OpenAPI; interfaces generated from the contract; errors as RFC 9457 problem details | The contract in `src/main/resources/openapi.yaml`; the controllers in `controller` |

Decisions: [0001 Organise the code in layers](docs/adr/0001-organise-the-code-in-layers.md), [0002 Store data in PostgreSQL with Flyway migrations](docs/adr/0002-store-data-in-postgresql-with-flyway-migrations.md), [0003 Define the HTTP API contract first](docs/adr/0003-define-the-http-api-contract-first.md)

API: [openapi.yaml](src/main/resources/openapi.yaml)
<!-- horreo:architecture:end -->
EOF
} >> README.md
