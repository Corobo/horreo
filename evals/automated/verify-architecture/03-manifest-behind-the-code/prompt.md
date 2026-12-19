---
description: >-

  Automates evals/verify-architecture/03-manifest-behind-the-code.md on a
  copy of examples/java-vertical-slice-inventory whose manifest lost its
  messaging-consumer table, with the fix picked in the prompt: the add-on
  is recorded again with the options the code has, and no source changes.
plugins: ["../../../../plugins/horreo"]
tags: [verify-architecture]
max_turns: 40
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Is the manifest of this service up to date?

If the code has an add-on that the manifest lacks, record it in the
manifest with the options the code has. That is the only fix I pick; do
it without asking me to confirm.
