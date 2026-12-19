---
description: >-
  A negative counterpart of evals/add-github-actions/01-with-dockerfile.md:
  a copy of examples/java-modular-monolith-shop already has
  .github/workflows/ci.yml, so the skill says so and changes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [add-github-actions]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add CI on GitHub Actions that builds, tests and publishes the image.
