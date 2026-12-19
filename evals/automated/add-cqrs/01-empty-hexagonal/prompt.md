---
description: >-
  Automates the file checks of evals/add-cqrs/01-empty-hexagonal.md. The
  starting state is rendered from the scaffold-project templates.
plugins: ["../../../../plugins/horreo"]
tags: [add-cqrs]
max_turns: 60
timeout_seconds: 1800
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Set this service up with CQRS. There is no use case to classify yet. I
approve in advance the changes to existing files (ArchitectureTest and
the descriptions of the parent packages). Go ahead without asking me to
confirm.
