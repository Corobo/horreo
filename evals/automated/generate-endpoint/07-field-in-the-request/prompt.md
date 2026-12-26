---
description: >-
  Automates evals/generate-endpoint/07-field-in-the-request.md on a copy of
  examples/java-hexagonal-orders: a field in the request is not one of the
  exceptions, so the skill gives the reason and writes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [generate-endpoint]
max_turns: 30
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Use the generate-endpoint skill: the request of POST /orders, which our
clients already call, must also carry deliveryNote, a string of at most 200
characters. Go ahead without asking me to confirm.
