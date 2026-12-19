---
description: >-
  Automates evals/generate-event-handler/03-no-consumer.md on a copy of
  examples/java-layered-catalog, which has no messaging-consumer add-on.
plugins: ["../../../../plugins/horreo"]
tags: [generate-event-handler]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Listen to order events and update product popularity.
