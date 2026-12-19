---
description: >-
  Automates evals/add-container-setup/02-kafka-publisher.md on a copy of
  examples/java-hexagonal-orders, up to the files: the Dockerfile and a
  compose file with PostgreSQL and Kafka, derived from the manifest. The
  run has no container runtime, so the image is not built and compose is
  not started.
plugins: ["../../../../plugins/horreo"]
tags: [add-container-setup]
max_turns: 50
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access and no container runtime, so neither the
  Maven build nor Docker can run: do not run `./mvnw`, `mvn` or `docker`,
  and say in the summary that the build and the containers were not run.
---

Containerise this service and give me a compose file to run it locally.
Publish the application on host port 8080, the default.

Go ahead without asking me to confirm.
