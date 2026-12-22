---
description: >-
  Automates evals/generate-http-client/02-layered-contract-from-a-path.md,
  its first run, on a copy of examples/java-layered-catalog: without the
  contract of the other service it asks and writes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [generate-http-client]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Let us ask stock-service over HTTP how many units of a product are on
hand.
