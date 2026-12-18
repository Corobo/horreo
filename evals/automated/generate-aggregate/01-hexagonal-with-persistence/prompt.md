---
description: >-
  Automates the file checks of
  evals/generate-aggregate/01-hexagonal-with-persistence.md on a copy of
  examples/java-hexagonal-orders.
plugins: ["../../../../plugins/horreo"]
tags: [generate-aggregate]
max_turns: 80
timeout_seconds: 1200
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a refund aggregate: it belongs to an order, has an amount in cents
greater than zero, a reason, and can be approved or rejected only while it
is requested. A refund comes to exist when it is requested for an order.
I accept your model in advance, so go ahead without asking me.
