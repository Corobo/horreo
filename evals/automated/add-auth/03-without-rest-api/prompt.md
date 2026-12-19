---
description: >-
  Automates evals/add-auth/03-without-rest-api.md on a copy of
  examples/java-hexagonal-shipping, which has no rest-api: the skill stops,
  says that auth requires it, offers add-rest-api and changes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [add-auth]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add Keycloak security.
