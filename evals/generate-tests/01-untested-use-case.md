# generate-tests 01: use case test with fakes

## Starting state

The `java-modular-monolith-shop` example, where `GetOrderService` in the
orders module has no test.

## Prompt

> Write tests for GetOrderService.

## Expected result

The agent classifies it as a use case of a hexagonal module and writes a
plain unit test with the existing `InMemoryOrderRepository`.

## Checklist

- [ ] The test uses no Spring context and no Mockito.
- [ ] It covers an existing order and `OrderNotFoundException`.
- [ ] Only files under `src/test` changed.
- [ ] The build output shows the new test class ran.
