---
description: >-
  A negative counterpart of evals/generate-domain-event/08-one-more-field.md
  on a copy of examples/java-hexagonal-orders: one more value in the closed
  list of a published event is not one more field, so the skill writes
  nothing and says that the change is made by hand and does not need a
  second version by itself.
plugins: ["../../../../plugins/horreo"]
tags: [generate-domain-event]
max_turns: 30
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Use the generate-domain-event skill: the OrderCancelled event, which other
services already receive, must also be able to carry the reason
FRAUD_SUSPECTED. Go ahead without asking me to confirm.
