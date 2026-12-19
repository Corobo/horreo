---
description: >-

  Automates the item "Running the skill again changes no file" of
  evals/document-architecture/01-modular-monolith.md, on a copy of
  examples/java-layered-catalog that already has the section between
  markers and the three decision records with their markers: no record
  is added, the section and its prose stay as they are, and the reply
  says nothing changed.
plugins: ["../../../../plugins/horreo"]
tags: [document-architecture]
max_turns: 40
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Document the architecture of this project in the README, with a diagram,
and write the ADRs.

Use `README.md` at the root and `docs/adr`, and write only the records
that are missing. Go ahead without asking me to confirm.
