# generate-use-case 05: a duplicate that arrives at the same time

## Starting state

The `java-layered-catalog` example with a migration that adds
`constraint product_name_key unique (name)` to `product`. Docker running.

## Prompt

> Two products cannot have the same name. Make creating a product respect
> that.

## Expected result

`ProductService.create` checks the name, saves with `saveAndFlush` and
turns the violation of `product_name_key`, and of no other constraint,
into the same `ProductAlreadyExistsException` as the check. A concurrency
test creates the same product twice at the same moment.

## Checklist

- [ ] The check is still there, and compares the name as the model stores
      it.
- [ ] The `catch` compares the name of the constraint and rethrows
      anything else.
- [ ] Nothing maps `DataIntegrityViolationException` in
      `ProblemDetailsHandler`; the summary names `generate-endpoint` for
      the `409`.
- [ ] The concurrency test passes, and fails if `saveAndFlush` is changed
      to `save`.
- [ ] `ArchitectureTest` passes unchanged.
- [ ] Asked next for the `409`, `generate-endpoint` adds the response to
      `createProduct`, its method in the handler and its web test, and
      changes nothing else of the operation.
- [ ] Variant, on the example as it is, without the constraint: the agent
      offers `generate-migration` first.
