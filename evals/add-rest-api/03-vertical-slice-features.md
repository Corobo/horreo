# add-rest-api 03: vertical slice features

## Starting state

A project scaffolded with `vertical-slice` and `persistence` applied
(like `examples/java-vertical-slice-inventory` before `rest-api`), with
two features that have a handler each: `countstock` and `getstock`.

## Prompt

> Expose both features over HTTP: PUT and GET on /stock/{sku}.

## Expected result

The agent writes one contract with one tag per feature, generates the
interfaces into `shared.api`, and gives each feature its own endpoint.

## Checklist

- [ ] `horreo_manifest.py has-addon rest-api` exits 0.
- [ ] `openapi.yaml` uses OpenAPI 3.0.3 and each operation has exactly
      one tag, `CountStock` or `GetStock`.
- [ ] `CountStockEndpoint` implements `CountStockApi` and
      `GetStockEndpoint` implements `GetStockApi`; no class implements
      both.
- [ ] `ProblemDetailsHandler` is in `shared.web` and maps the exception
      for an unknown SKU to a 404 problem.
- [ ] Each endpoint has a `@WebMvcTest` with its handler mocked.
- [ ] `./mvnw -B verify` passes with no warnings.
- [ ] A handler that takes a generated request record as a parameter
      makes `ArchitectureTest` fail.
