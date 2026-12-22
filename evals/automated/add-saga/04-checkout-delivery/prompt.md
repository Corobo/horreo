---
description: >-
  A counterpart of evals/add-saga/01-order-fulfilment.md on a copy of
  examples/java-hexagonal-checkout, which already has one saga, so this is
  the second one and the manifest is not written again: book a courier,
  then insure the parcel, cancelling the courier if the insurance is
  refused. The prompt gives the name, the starting event, the steps, the
  compensations, the cancellation, the outcomes and the contracts, and
  approves the changes to existing files. The example has no
  scheduled-jobs, so the saga has no deadlines.
plugins: ["../../../../plugins/horreo"]
tags: [add-saga]
max_turns: 200
timeout_seconds: 3000
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a second saga, `CheckoutDelivery`, next to the fulfilment one.

- It starts when a checkout is placed: the `checkout-placed.v1` event
  this service already publishes on `checkout.checkout-events`. It is
  about the Checkout aggregate, and the checkout id is the saga's id.
- Step 1, shipping service: send `book-courier` with the checkout id and
  the customer id. Success reply `courier-booked`, failure reply
  `courier-unavailable`.
- Step 2, insurance service: send `insure-parcel` with the checkout id
  and the total of the checkout. Success reply `parcel-insured`, failure
  reply `parcel-refused`. It is the last step.
- Compensations: `book-courier` is undone with `cancel-courier`, sent to
  the shipping service, and `insure-parcel` with `cancel-policy`, sent to
  the insurance service; both carry the checkout id. A courier that was
  unavailable needs no compensation.
- Cancellation: a customer may cancel the checkout at any moment, before
  or after the delivery is arranged. The service already publishes that
  as `checkout-cancelled.v1` on `checkout.checkout-events`. The delivery
  is then undone.
- Deadlines: none. I do not want `scheduled-jobs` for now.
- Outcome: on success the checkout does not change, and nothing else
  acts on its state. On either failure the checkout is cancelled with
  the reason `DELIVERY_UNAVAILABLE`; if it is already cancelled, leave
  it as it is.
- Contracts, agreed with both services: the command types are
  `io.github.corobo.shop.shipping.book-courier.v1` and
  `io.github.corobo.shop.shipping.cancel-courier.v1` on the topic
  `shipping.courier-commands`, and
  `io.github.corobo.shop.insurance.insure-parcel.v1` and
  `io.github.corobo.shop.insurance.cancel-policy.v1` on
  `insurance.policy-commands`. The replies are
  `io.github.corobo.shop.shipping.courier-booked.v1` and
  `io.github.corobo.shop.shipping.courier-unavailable.v1` on
  `shipping.courier-events`, and
  `io.github.corobo.shop.insurance.parcel-insured.v1` and
  `io.github.corobo.shop.insurance.parcel-refused.v1` on
  `insurance.policy-events`. Every reply carries `checkoutId` in its
  payload.

That table of steps is confirmed. I approve in advance the changes to
existing files (Destinations, the configuration classes, asyncapi.yaml
and the test configuration). Go ahead without asking me to confirm.
