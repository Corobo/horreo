---
description: >-
  Automates evals/generate-tests/02-broad-target.md on a copy of
  examples/java-vertical-slice-inventory: a broad request gets a list to
  choose from before any test is written.
plugins: ["../../../../plugins/horreo"]
tags: [generate-tests]
max_turns: 30
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add whatever tests are missing.
