---
description: >-
  Automates the first item of evals/scaffold-project/01-hexagonal-service.md:
  with nothing confirmed, the agent proposes its choices and writes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [scaffold-project]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Create a new service called orders-service for com.acme. I want hexagonal
architecture.
