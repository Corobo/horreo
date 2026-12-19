---
description: >-
  A negative counterpart of evals/add-rest-api/01-layered-crud.md: on a
  copy of examples/java-layered-catalog the rest-api add-on is already
  applied, so the skill says so, names the generator for one more endpoint
  and changes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [add-rest-api]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a REST API with an OpenAPI contract.
