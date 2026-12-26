---
description: >-
  The other half of 09-named-plan-confirms, a counterpart of
  evals/generate-migration/01-required-column.md: the same document
  without the origin of the existing products, which has no default, so
  the skill asks for it and writes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [generate-migration]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Make the schema change described in docs/product-origin.md.
