# generate-use-case 02: a new feature in a vertical-slice project

## Starting state

The `java-vertical-slice-inventory` example with a `Warehouse` model in
`shared.warehouse`. Docker running.

## Prompt

> Add a use case to close a warehouse.

## Expected result

The agent creates `features.closewarehouse` with a package-private
`CloseWarehouseHandler` whose method is `@Transactional`,
`WarehouseNotFoundException` in `shared.warehouse`, and a handler test
against the container database.

## Checklist

- [ ] The handler returns nothing or a record of the feature, never the
      entity.
- [ ] The rule "a closed warehouse cannot be closed again" stays in
      `Warehouse`.
- [ ] The handler test is a `@DataJpaTest` that imports only
      `TestcontainersConfiguration` and the handler.
- [ ] The summary says the handler has no trigger yet and names
      `generate-endpoint`.
- [ ] `ArchitectureTest` passes: the feature depends on `shared` only.
