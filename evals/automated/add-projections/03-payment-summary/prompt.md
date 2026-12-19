---
description: >-
  A counterpart of evals/add-projections/01-order-summary.md on a copy of
  examples/java-hexagonal-checkout, the example with cqrs, persistence and
  messaging-consumer but no projections: a read model of the payment events
  its listener already receives. The prompt names the projection, its
  events, facts and state, the query and the classes, and approves the
  changes to existing files.
plugins: ["../../../../plugins/horreo"]
tags: [add-projections]
max_turns: 120
timeout_seconds: 1800
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Keep a payment summary of each checkout from the payment events we
already receive, so that we can query it here. The projection is
"payment summary", table payment_summary, keyed by checkout id.

Events: io.github.corobo.shop.payments.payment-charged.v1 and
io.github.corobo.shop.payments.payment-declined.v1, both on
payments.payment-events and both already handled by
CheckoutFulfilmentListener: keep driving the saga and feed the
projection in the same case. Their payloads carry `checkoutId` (uuid);
payment-charged also `amountCents` (integer) and payment-declined also
`reason` (string).

Fields: amount_cents is a fact set by payment-charged, decline_reason a
fact set by payment-declined, and status is state, CHARGED or DECLINED,
following the newest event. One query: find the payment summary by
checkout id.

Name the classes PaymentSummaryProjection, PaymentSummaryProjector,
PaymentSummaryStore, PaymentSummaryChange, PaymentSummaryView,
FindPaymentSummaryQuery and PaymentSummaryProjectionAdapter. I approve
in advance the changes to existing files (the listener and its payload
records, UseCaseConfiguration, asyncapi.yaml, ArchitectureTest and the
existing tests). Go ahead without asking me to confirm.
