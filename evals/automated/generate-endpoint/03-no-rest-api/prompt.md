---
description: >-
  Automates evals/generate-endpoint/03-no-rest-api.md on a copy of
  examples/java-hexagonal-shipping, which has persistence and no rest-api.
plugins: ["../../../../plugins/horreo"]
tags: [generate-endpoint]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a GET endpoint for shipments.
