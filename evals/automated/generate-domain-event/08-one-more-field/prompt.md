---
description: >-
  Automates evals/generate-domain-event/08-one-more-field.md on a copy of
  examples/java-hexagonal-orders, up to the build: the customer id, which
  the order already holds, joins the payload of order-cancelled.v1.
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

Use the generate-domain-event skill: the OrderCancelled event, which other
services already receive, must also carry customerId, a UUID, the id of the
customer of the order. The Order already has it. Go ahead without asking me
to confirm.
