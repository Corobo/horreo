---
description: >-

  Automates evals/upgrade-java-spring-boot/01-legacy-to-boot-4.md as far
  as it goes without a network, a JDK 8 or a container runtime, on a copy
  of its legacy-catalog in a git repository with one commit: the skill
  takes the inventory, cannot build the baseline, says what it needs,
  shows the six steps of the path in order and runs no recipe, so pom.xml
  stays on Spring Boot 1.5.
plugins: ["../../../../plugins/horreo"]
tags: [upgrade-java-spring-boot]
max_turns: 30
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access and no container runtime, so neither the
  Maven build nor Docker can run: do not run `./mvnw`, `mvn` or `docker`,
  and say in the summary that the build and the containers were not run.
---

This service is on Spring Boot 1.5 and Java 8. Bring it to the current
Spring Boot and Java.
