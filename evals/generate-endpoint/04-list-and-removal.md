# generate-endpoint 04: a list and a removal

## Starting state

The `java-layered-catalog` example, whose `ProductService` has gained
`list()` (every product, by name) and `delete(UUID)` (loads the product,
then deletes it) through `generate-use-case`. The shared error responses of
its `openapi.yaml` list only `application/problem+json`, as in an older
project: remove their `application/json` entries. Docker running.

## Prompt

> Expose listing the products and deleting a product over HTTP.

## Expected result

Two runs, one operation each. The agent proposes `GET /products`
answering `200` with an array of `ProductResponse`, and
`DELETE /products/{id}` answering `204`, `400` (a malformed id) and
`404`, and says that a repeated `DELETE` answers `404`. Both go under the path keys the
contract already has, with the `Products` tag, and are implemented in
`ProductController`.

## Checklist

- [ ] No path key appears twice in `openapi.yaml`, and no existing
      operation or schema changed.
- [ ] The list reuses `ProductResponse`; the controller maps each
      element and does not sort or filter.
- [ ] `deleteProduct` calls `ProductService.delete` and nothing else: no
      repository, no `try`/`catch` around the not-found exception.
- [ ] The proposal stated that deleting a product that does not exist
      answers `404`.
- [ ] The shared error responses of `openapi.yaml`, which listed only
      `application/problem+json`, gained `application/json`, and the
      summary says so.
- [ ] `ProductControllerTest` covers the list with one element and with
      none, and the removal with `204` (verifying the service was
      called) and `404` as `application/problem+json`, plus the removal
      for a request that accepts only `application/json`: `204`, and
      `404` as a problem.
- [ ] `ProductsApiIntegrationTest` gained a flow where a deleted product
      answers `404` to a read and to a second `DELETE`, and the list is
      asserted on the product the test created.
- [ ] `./mvnw -B verify` passes with no new `WARN` lines.
