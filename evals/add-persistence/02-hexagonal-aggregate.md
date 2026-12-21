# add-persistence 02: hexagonal aggregate stays free of JPA

## Starting state

A `hexagonal` project with an `Order` aggregate, an `OrderRepository`
outbound port and use cases with in-memory fakes, and no persistence.
Docker running.

## Prompt

> Add a database for orders.

## Expected result

The agent implements `OrderRepository` in
`infrastructure.adapter.out.persistence` with a separate JPA entity, adds
`Order.restore` if missing after asking, and wires the use cases with
`UseCaseTransactions`.

## Checklist

- [ ] No class under `domain` or `application` imports
      `jakarta.persistence` or Spring.
- [ ] `UseCaseConfiguration` registers every use case through
      `UseCaseTransactions.readWrite` or `readOnly`.
- [ ] `OrderPersistenceAdapterTest` saves and restores an aggregate
      against the container database, calling `flush()` and `clear()` on
      a `TestEntityManager` between the save and the read.
- [ ] `./mvnw -B verify` passes and `ArchitectureTest` includes
      `jpa_is_only_used_by_the_persistence_adapter`.
- [ ] The agent showed the diff before changing `ApplicationTests`.
