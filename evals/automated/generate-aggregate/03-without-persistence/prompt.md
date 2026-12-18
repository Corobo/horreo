---
description: >-
  Automates evals/generate-aggregate/03-without-persistence.md on a
  hexagonal project rendered from the scaffold-project templates.
plugins: ["../../../../plugins/horreo"]
tags: [generate-aggregate]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Model a coupon that can be redeemed once before it expires. A coupon is
issued with a code and an expiry time. I accept your model in advance, so
go ahead without asking me.
