---
description: >-
  Automates evals/generate-migration/02-unique-constraint.md on a copy of
  examples/java-layered-catalog, with the question about existing
  duplicates answered in the prompt.
plugins: ["../../../../plugins/horreo"]
tags: [generate-migration]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Make product names unique. There are no duplicate names today, so
nothing needs cleaning up first. Go ahead without asking me to confirm.
