---
description: >-
  Automates evals/add-saga/02-missing-consumer.md up to the offer, on a
  copy of examples/java-hexagonal-orders, which publishes to Kafka and
  consumes nothing: the skill says the replies need messaging-consumer,
  offers add-messaging-consumer and changes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [add-saga]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Orchestrate a saga that authorizes the payment and then allocates a
shipment, voiding the authorization if no shipment is available.
