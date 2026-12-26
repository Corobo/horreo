# Product origin

Every product states how it entered the catalog.

- `product` gets a required column `origin`, `API` or `IMPORT`, checked by
  the database and by `Product`.
- A product created through the HTTP API is `API`.
- The products that already exist are `IMPORT`.
- The service is stopped for the release: no instance of the previous one
  runs against the new schema.
- The HTTP contract does not change in this step.
