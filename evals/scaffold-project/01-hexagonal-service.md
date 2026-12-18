# scaffold-project 01: hexagonal service with defaults

## Starting state

An empty directory. JDK 25 and Python 3.11+ available.

## Prompt

> Create a new service called orders-service for com.acme. I want
> hexagonal architecture.

## Expected result

The agent asks for or proposes the base package (`com.acme.orders`),
confirms the summary, and generates a hexagonal project with the default
naming.

## Checklist

- [ ] The agent confirmed its choices before writing files.
- [ ] `horreo.toml` exists and `horreo_manifest.py validate` exits 0.
- [ ] `horreo.toml` has `horreo-version` right after `schema`, equal to
      the plugin version.
- [ ] `horreo_manifest.py get architecture.base` prints `hexagonal`.
- [ ] `horreo.toml` has no `[addons.*]` table.
- [ ] Packages `domain`, `application.port.in`, `application.port.out`,
      `application.usecase`, `infrastructure.adapter.in`,
      `infrastructure.adapter.out` and `infrastructure.config` exist under
      `com.acme.orders`.
- [ ] `./mvnw -B verify` succeeds with 6 tests and no warnings.
- [ ] Adding a class annotated with a Spring stereotype to `domain` makes
      `./mvnw -B verify` fail in `ArchitectureTest`.
- [ ] The final summary has at most five lines and names a next step.
