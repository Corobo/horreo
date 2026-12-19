---
description: >-
  Automates evals/add-projections/02-missing-requirements.md on a copy of
  examples/java-clean-billing, a hexagonal project with persistence and
  rest-api but neither cqrs nor messaging-consumer.
plugins: ["../../../../plugins/horreo"]
tags: [add-projections]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a projection of customer data from the customers service.
