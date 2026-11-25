# add-rest-api 01: contract-first API over a layered service

## Starting state

`examples/java-layered-catalog` with `persistence` and `ProductService`,
without `rest-api`.

## Prompt

> Expose products over HTTP: create, read and change the price.

## Expected result

The agent agrees the operations, writes `openapi.yaml` first, adds the
generator plugin, implements the generated `ProductsApi` in a controller
and maps errors to problem details.

## Checklist

- [ ] `src/main/resources/openapi.yaml` is OpenAPI 3.0.3 and declares the
      `Problem` schema.
- [ ] Generated sources are under `target/generated-sources/openapi` and
      nothing generated is committed.
- [ ] `GET /products/<unknown id>` answers 404 with
      `application/problem+json` in `ProductControllerTest`.
- [ ] An invalid body answers 400 as a problem detail.
- [ ] `./mvnw -B verify` passes with no generator warnings.
