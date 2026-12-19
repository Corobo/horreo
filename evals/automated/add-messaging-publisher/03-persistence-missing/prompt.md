---
description: >-
  Automates evals/add-messaging-publisher/03-without-persistence.md on a
  hexagonal project rendered from the scaffold-project templates, with no
  add-ons.
plugins: ["../../../../plugins/horreo"]
tags: [add-messaging-publisher]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Publish events to Kafka.
