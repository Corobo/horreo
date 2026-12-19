---
description: >-
  A counterpart of evals/add-messaging-consumer/02-kafka-dlt.md on a copy
  of examples/java-hexagonal-orders, which publishes to Kafka and has no
  consumer. The prompt gives the producer's contract, what the event
  triggers and the listener's name, and approves the changes to existing
  files.
plugins: ["../../../../plugins/horreo"]
tags: [add-messaging-consumer]
max_turns: 100
timeout_seconds: 1800
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

When support-service publishes an order cancellation request, cancel
the order with the existing CancelOrderUseCase (the request comes from
the customer, through support). Their contract: Kafka topic
support.order-requests, a CloudEvents envelope like ours, type
com.acme.support.order-cancellation-requested.v1, and a payload with
`orderId` (uuid) and `requestedAt` (date-time), of which we only need
orderId. Same broker as our publisher, inbox idempotency and the
default retries. Name the listener OrderRequestsListener.

I approve in advance the changes to existing files (pom.xml,
application.yaml, asyncapi.yaml, Destinations, MessagingConfiguration,
TestcontainersConfiguration and ArchitectureTest). Go ahead without
asking me to confirm.
