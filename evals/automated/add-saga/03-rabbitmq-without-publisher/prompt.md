---
description: >-
  Automates evals/add-saga/03-refused.md on a copy of
  examples/java-hexagonal-shipping, a RabbitMQ consumer with no publisher:
  the skill names the missing messaging-publisher and the broker that is
  not built yet for sagas, and changes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [add-saga]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a saga that books a carrier and then sends the customer an email; if
the email fails, cancel the booking.
