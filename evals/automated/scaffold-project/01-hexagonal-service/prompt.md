---
description: >-
  Automates part of evals/scaffold-project/01-hexagonal-service.md. The
  confirmation is given up front; 01-asks-before-writing checks that the
  agent asks for it.
plugins: ["../../../../plugins/horreo"]
tags: [scaffold-project]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Create a new service called orders-service for com.acme, here in the
current directory. I want hexagonal architecture. Use the base package com.acme.orders and the defaults for
everything else, with no add-ons. I confirm this summary in advance, so go
ahead without asking me, and do not initialise git.
