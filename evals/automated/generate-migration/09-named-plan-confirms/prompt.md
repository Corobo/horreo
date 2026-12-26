---
description: >-
  A layered counterpart of evals/generate-migration/01-required-column.md
  on a copy of examples/java-layered-catalog: the document that the prompt
  names answers every question, so the skill does not ask again and says
  what it took as confirmed.
plugins: ["../../../../plugins/horreo"]
tags: [generate-migration]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Make the schema change described in docs/product-origin.md.
