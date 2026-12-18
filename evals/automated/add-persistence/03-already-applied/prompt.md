---
description: >-
  Automates evals/add-persistence/03-already-applied.md on a copy of
  examples/java-layered-catalog.
plugins: ["../../../../plugins/horreo"]
tags: [add-persistence]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add persistence with PostgreSQL.
