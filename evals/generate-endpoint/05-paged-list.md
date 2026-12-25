# generate-endpoint 05: a list in pages

## Starting state

The `java-layered-catalog` example without the method `invalidParameter` of
its `ProblemDetailsHandler`, as in an older project. Docker running.

## Prompt

> Expose the products over HTTP, by name, in pages, and let the caller
> filter by a maximum price.

## Expected result

`generate-use-case` writes `ProductService.list(Long maxPriceCents, int
page, int size)` on a query that orders by name and then by id, and
`generate-endpoint` adds `GET /products` with `page`, `size` and an
optional `maxPriceCents`, answering an array.

## Checklist

- [ ] The service and the controller use no type of Spring Data, and
      `ArchitectureTest` passes unchanged.
- [ ] `page` and `size` have a default, a minimum and a maximum in the
      contract, which lists `'400'`. The last page allowed, with the
      largest size, answers `200` and `[]`.
- [ ] `ProblemDetailsHandler` maps `ConstraintViolationException`, which
      it did not in the starting state, and a web test breaks each limit.
- [ ] A test stores several products with the same name, reads every page
      and finds each product once, tied ones by id. It fails if the query
      does not order by id.
- [ ] A request without the filter returns products of any price.
- [ ] The summary says that there is no total, and that a page shorter
      than `size` is the last one.
- [ ] Variant, "expose the products over HTTP" with no mention of pages:
      the list is not paged.
