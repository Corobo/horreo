---
description: >-
  A negative counterpart of evals/add-observability/01-vertical-slice-defaults.md:
  on a copy of examples/java-modular-monolith-shop the observability add-on
  is already applied, and it is project-wide also on a modular base, so the
  skill says so and changes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [add-observability]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add OpenTelemetry tracing and health probes.
