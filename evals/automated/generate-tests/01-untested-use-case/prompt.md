---
description: >-
  Automates evals/generate-tests/01-untested-use-case.md on a copy of
  examples/java-modular-monolith-shop, where GetOrderService in the orders
  module has no test.
plugins: ["../../../../plugins/horreo"]
tags: [generate-tests]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Write tests for GetOrderService.
