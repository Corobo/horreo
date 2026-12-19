---
description: >-

  Automates evals/adopt-project/03-old-stack.md on a copy of
  evals/upgrade-java-spring-boot/legacy-catalog (Spring Boot 1.5, Java 8):
  detection reports both as blockers, so the skill writes no manifest and
  names upgrade-java-spring-boot.
plugins: ["../../../../plugins/horreo"]
tags: [adopt-project]
max_turns: 30
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Adopt this project with horreo.
