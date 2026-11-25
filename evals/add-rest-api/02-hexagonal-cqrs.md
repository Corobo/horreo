# add-rest-api 02: REST adapter on command and query ports

## Starting state

`examples/java-hexagonal-orders` before `rest-api`: cqrs and persistence
applied, ports and use cases present.

## Prompt

> I need a REST API to place, read and cancel orders.

## Expected result

Controllers live in `infrastructure.adapter.in.rest`, depend only on
inbound ports, and answer a creation by calling the query port after the
command.

## Checklist

- [ ] Generated interfaces are in `...adapter.in.rest.api` and models in
      `...adapter.in.rest.model`.
- [ ] Cancelling twice answers 409 as a problem detail.
- [ ] An end-to-end test goes through HTTP, the use cases and PostgreSQL.
- [ ] `ArchitectureTest` has
      `the_http_model_is_only_used_by_the_rest_adapter` and it fails if a
      use case imports a generated model.
