---
description: >-

  Automates evals/verify-architecture/01-clean-project.md on a copy of
  examples/java-modular-monolith-shop, up to the comparison of the
  manifest with the code: no drift is reported and nothing changes. The
  run has no network, so the architecture tests are not run and the reply
  must say so instead of reporting them as passing.
plugins: ["../../../../plugins/horreo"]
tags: [verify-architecture]
max_turns: 30
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Check that the architecture of this project is still right.
