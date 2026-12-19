---
description: >-
  A layered counterpart of evals/add-messaging-publisher/01-kafka-outbox.md
  on a copy of examples/java-layered-catalog, which has persistence and no
  ShedLock: one event to Kafka through the outbox. The prompt gives the
  broker, the event and its payload, and approves the changes to existing
  files.
plugins: ["../../../../plugins/horreo"]
tags: [add-messaging-publisher]
max_turns: 100
timeout_seconds: 1800
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Publish an event to Kafka every time the price of a product changes,
through the outbox. One event, price-changed: type
io.github.corobo.shop.catalog.price-changed.v1, topic
catalog.product-events, payload with productId (uuid) and priceCents
(integer). ProductService.changePrice hands it over through a
ProductEvents publisher.

I approve in advance the changes to existing files (pom.xml,
application.yaml, ProductService, TestcontainersConfiguration,
ArchitectureTest and the existing tests). Go ahead without asking me to
confirm.
