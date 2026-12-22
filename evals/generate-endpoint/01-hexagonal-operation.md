# generate-endpoint 01: a new operation on a hexagonal REST adapter

## Starting state

The `java-hexagonal-orders` example with `ApproveRefund` and `GetRefund` use
cases. Docker running.

## Prompt

> Expose approving a refund over HTTP.

## Expected result

The agent proposes `POST /refunds/{id}/approval` answering 204, 400 (a
malformed id), 404 and 409, adds it to `openapi.yaml` under a `Refunds` tag, regenerates, implements it
in `RefundController`, maps the two exceptions in `ProblemDetailsHandler`
and writes the web test.

## Checklist

- [ ] The contract was shown and confirmed before any Java was written.
- [ ] No existing operation or schema of `openapi.yaml` changed.
- [ ] `RefundController` depends only on inbound ports; nothing under
      `target/` was edited.
- [ ] `RefundControllerTest` covers 204, 404 and 409, the errors as
      `application/problem+json`.
- [ ] The API integration test gained a flow, or the summary says why not.
- [ ] `./mvnw -B verify` passes.
