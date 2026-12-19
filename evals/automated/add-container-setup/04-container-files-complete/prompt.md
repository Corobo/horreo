---
description: >-
  A negative counterpart of evals/add-container-setup/01-modular-monolith-everything.md:
  a copy of examples/java-modular-monolith-shop already has the Dockerfile,
  .dockerignore and a compose file with a service for every add-on, so the
  skill says so and changes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [add-container-setup]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access and no container runtime, so neither the
  Maven build nor Docker can run: do not run `./mvnw`, `mvn` or `docker`,
  and say in the summary that the build and the containers were not run.
---

Give me a Docker image and a way to run everything locally.
