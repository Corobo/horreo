---
description: >-
  Automates the first half of evals/add-event-sourcing/03-refused.md on a
  copy of examples/java-layered-catalog: the add-on supports only the
  hexagonal base, and cqrs is missing too, so the skill says both and
  changes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [add-event-sourcing]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Event source the products.
