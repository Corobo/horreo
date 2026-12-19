---
description: >-

  Automates evals/adopt-project/01-example-without-manifest.md on a copy
  of examples/java-hexagonal-orders without its horreo.toml, with the
  proposal accepted in the prompt: the manifest written has the base, the
  naming and the five add-ons of the example, and nothing else is added.
plugins: ["../../../../plugins/horreo"]
tags: [adopt-project]
max_turns: 50
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

This service has no horreo.toml. Set it up so I can use the horreo
skills on it.

The build passes: I ran `./mvnw -B verify` just before asking, so do not
wait for it. Take the project values, the base and the add-ons as
detection reports them. Write the manifest without asking me to confirm.
