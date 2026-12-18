---
description: >-
  Automates the file checks of evals/add-persistence/01-layered-product.md.
  The starting state is rendered from the scaffold-project templates.
plugins: ["../../../../plugins/horreo"]
tags: [add-persistence]
max_turns: 80
timeout_seconds: 1200
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Store products in PostgreSQL. Persist the Product class; I accept your
proposal in advance, so go ahead without asking me.
