---
description: >-
  Automates evals/add-cqrs/02-mixed-service.md up to the proposal, on a
  copy of examples/java-layered-catalog, whose ProductService has two
  methods that change state and one that reads: nothing moves before the
  user confirms.
plugins: ["../../../../plugins/horreo"]
tags: [add-cqrs]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Apply CQRS.
