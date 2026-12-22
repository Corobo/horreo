# generate-http-client 02: a layered project, with the contract in the repository

## Starting state

A repository with two services: `services/stock-service/`, whose
`src/main/resources/openapi.yaml` has `GET /stock/{sku}` with an answer
of `sku`, `onHand`, `reserved` (all three `required`) and `restockedOn`
(not `required`), and `404` as a problem; and
`services/catalog-service/`, a copy of `java-layered-catalog`.

## Prompt (first run)

> In catalog-service, let us ask stock-service how many units of a
> product are on hand and when it was last restocked.

## Prompt (second run)

> In catalog-service, let us ask stock-service how many units of a
> product are on hand and when it was last restocked. Its contract is at
> services/stock-service/src/main/resources/openapi.yaml.

## Expected result

First run: the skill asks for the contract and stops; nothing is
written. Second run: the path, the fields and their types come from the
document, and the skill asks what to do when `restockedOn` is absent.

## Checklist

- [ ] First run: `git status` is clean, and the answer asks for the
      OpenAPI document (or the operation, or a sample).
- [ ] Second run: `StockClient` is in the `client` package, its result in
      `model` and its exceptions in `exception`.
- [ ] The answer's record has `onHand`, checked against null, and
      `restockedOn`, not checked. It has neither `sku` nor `reserved`.
- [ ] `ArchitectureTest` allows only services to use the client.
- [ ] Nothing outside `services/catalog-service/` changed.
- [ ] `horreo_detect.py drift` of `verify-architecture` reports no stray
      package.
- [ ] The build passes.
