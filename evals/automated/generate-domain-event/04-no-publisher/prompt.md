---
description: >-
  A negative counterpart of evals/generate-domain-event/02-first-event.md:
  an event for other services in examples/java-layered-catalog, which has
  no messaging-publisher add-on. The skill stops and offers the add-on.
plugins: ["../../../../plugins/horreo"]
tags: [generate-domain-event]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Other services need to know when a product is created. Publish an
event for them.
