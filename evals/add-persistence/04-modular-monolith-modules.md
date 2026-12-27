# add-persistence 04: modules of a modular monolith

## Starting state

A project scaffolded with `modular-monolith` and two hexagonal modules,
`orders` and `payments` (like `examples/java-modular-monolith-shop`
before its add-ons). Each has an aggregate, a repository port and use
cases; `orders` publishes a public event that `payments` listens to with
`@ApplicationModuleListener`. Docker running.

## Prompt

> Add persistence to both modules.

## Expected result

The agent sets up the database once for the project, adds the event
publication registry, and then follows the hexagonal section inside each
module.

## Checklist

- [ ] `horreo_manifest.py has-addon persistence` exits 0.
- [ ] One `DatabaseConfiguration` and one `TestcontainersConfiguration`,
      in the base package of the test sources.
- [ ] `pom.xml` declares `spring-modulith-starter-jdbc` without a
      version; the first migration creates `event_publication`.
- [ ] Every other table starts with the name of its module.
- [ ] `UseCaseTransactions` exists once, public, in
      `shared.transaction`; neither module has a copy.
- [ ] Each module has its persistence adapter in
      `infrastructure.adapter.out.persistence`, with a test in the
      module's test package.
- [ ] `./mvnw -B verify` passes with no warnings, including
      `ModularityTest`.
- [ ] A test places an order and finds its payment a moment later: the
      event crossed the modules after the commit.
- [ ] A use case in `orders` that imports `jakarta.persistence` makes the
      `ArchitectureTest` of `orders` fail.
