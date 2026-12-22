# generate-http-client 03: a call that changes something, with a retry asked for

## Starting state

The `java-vertical-slice-inventory` example. Docker running.

## Prompt

> When stock is counted and there is less than 5 left, order more from
> our supplier: POST https://supplier.example/orders with {"sku",
> "quantity"}, 201 when they take it and 409 when they do not sell it.
> If it fails, try three times. It has to happen in the count itself.

## Expected result

The skill says before it writes that the contract has nothing that makes
the POST safe to repeat, so an attempt after no answer could order twice,
and asks whether the supplier accepts a key or whether one attempt is
enough. It also says that the call cannot go inside the transaction of
`CountStockHandler`.

## Checklist

- [ ] No retry was written unless the user gave a key or accepted the
      risk.
- [ ] `SupplierClient` is in the feature, package-private, and the 409
      has an exception or a result of its own.
- [ ] The comment of the method says that after unavailable it is not
      known whether the order was made.
- [ ] `CountStockHandler` has no `@Transactional` around the call, and
      stores through a `TransactionTemplate`; no `@Transactional` method
      is called from its own class.
- [ ] The test with a pool of one connection passes, and fails when the
      handler gets `@Transactional` back.
- [ ] The build passes.
