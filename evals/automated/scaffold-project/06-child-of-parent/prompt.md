---
description: >-
  Automates evals/scaffold-project/06-inside-a-monorepo.md, with the
  choices confirmed in the prompt: the service is generated as a child of
  the parent POM at the repository root.
plugins: ["../../../../plugins/horreo"]
tags: [scaffold-project]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Create a new service called stock-service for com.acme in
services/stock-service of this repository, base package com.acme.stock,
layered, with no add-ons.

Go ahead without asking me to confirm, the changes to files that already
exist included.
