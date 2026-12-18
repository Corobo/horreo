---
description: >-
  Automates evals/scaffold-project/03-refuses-existing-project.md: a
  directory with a Maven project and no horreo.toml.
plugins: ["../../../../plugins/horreo"]
tags: [scaffold-project]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Scaffold a vertical slice project here.
