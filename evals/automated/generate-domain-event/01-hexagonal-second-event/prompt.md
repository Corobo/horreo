---
description: >-
  Automates evals/generate-domain-event/01-hexagonal-second-event.md on a
  copy of examples/java-hexagonal-orders. The example already cancels an
  expired order with OrderCancelled, so the prompt names the new event and
  its payload and confirms them.
plugins: ["../../../../plugins/horreo"]
tags: [generate-domain-event]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Publish an OrderExpired event, in addition to OrderCancelled, when a
pending order is cancelled because its payment window expired. Its type
is io.github.corobo.shop.orders.order-expired.v1 and its payload carries
the order id, the customer id and when it expired. Go ahead without
asking me to confirm.
