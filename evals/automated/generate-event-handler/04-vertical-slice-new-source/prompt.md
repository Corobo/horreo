---
description: >-
  A counterpart of evals/generate-event-handler/01-vertical-slice-listener.md
  on a copy of examples/java-vertical-slice-inventory: a new Kafka source
  whose event calls the existing count stock handler. The prompt gives the
  publisher's contract and confirms.
plugins: ["../../../../plugins/horreo"]
tags: [generate-event-handler]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

When warehouse-service publishes a stock count, record it with the
existing count stock feature. Its contract: Kafka topic
warehouse.stock-events, CloudEvents envelope like ours, type
com.acme.warehouse.stock-counted.v1, and a payload with `sku` (string),
`unitsOnHand` (integer), `countedBy` (string) and `countedAt`
(date-time). Go ahead without asking me to confirm.
