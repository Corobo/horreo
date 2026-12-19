---
description: >-
  Automates evals/add-scheduled-jobs/02-without-persistence.md on a layered
  project rendered from the scaffold-project templates, with no add-ons.
plugins: ["../../../../plugins/horreo"]
tags: [add-scheduled-jobs]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a nightly cleanup job.
