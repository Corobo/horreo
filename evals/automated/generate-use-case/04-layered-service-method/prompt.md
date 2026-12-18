---
description: >-
  A layered case for evals/generate-use-case/01-hexagonal-command-cqrs.md:
  a use case on an aggregate whose operation already exists, on a copy of
  examples/java-layered-catalog.
plugins: ["../../../../plugins/horreo"]
tags: [generate-use-case]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a use case to rename a product. Go ahead without asking me to confirm.
