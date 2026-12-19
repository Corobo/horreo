---
description: >-

  Automates evals/upgrade-java-spring-boot/03-already-current.md on a
  copy of examples/java-layered-catalog (Spring Boot 4.2.0, Java 25): the
  skill names the versions, says they are the end of the path and runs no
  recipe.
plugins: ["../../../../plugins/horreo"]
tags: [upgrade-java-spring-boot]
max_turns: 30
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Upgrade this project's Spring Boot.
