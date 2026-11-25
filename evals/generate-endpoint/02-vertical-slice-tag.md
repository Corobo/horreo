# generate-endpoint 02: one tag per feature

## Starting state

The `java-vertical-slice-inventory` example with a `closewarehouse` feature
that has only a handler. Docker running.

## Prompt

> Expose closing a warehouse over HTTP.

## Expected result

The agent adds the operation with the tag `CloseWarehouse`, lists the tag at
the top of the contract, and writes `CloseWarehouseEndpoint` implementing
the generated `CloseWarehouseApi`, with its web test.

## Checklist

- [ ] The operation has exactly one tag, named after the feature.
- [ ] The endpoint calls only `CloseWarehouseHandler`; the handler's
      signature has no generated types.
- [ ] Exceptions in `shared` are mapped in
      `shared.web.ProblemDetailsHandler`.
- [ ] `the_http_model_is_only_used_by_endpoints` still passes.
