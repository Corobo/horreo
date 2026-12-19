---
description: >-
  A negative counterpart of
  evals/add-messaging-consumer/03-vertical-slice-kafka.md: on a copy of
  examples/java-vertical-slice-inventory the messaging-consumer add-on is
  already applied, so the skill says so, names the generator for one more
  event and changes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [add-messaging-consumer]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a Kafka consumer so this service can react to events from other
services.
