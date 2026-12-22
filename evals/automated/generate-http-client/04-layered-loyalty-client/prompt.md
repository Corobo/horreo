---
description: >-
  A layered counterpart of evals/generate-http-client/01-hexagonal-read.md:
  a read of another service from a copy of examples/java-layered-catalog,
  with the contract, the timeouts and the changes approved in the prompt.
plugins: ["../../../../plugins/horreo"]
tags: [generate-http-client]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

The catalog has to ask loyalty-service for the discount of a customer:
GET /members/{customerId} answers 200 with {"percentOff": 15, "since":
"2024-01-01"}, or 404 when the customer is not a member. We only need
the discount. It asks for no credentials, and the usual timeouts are
fine. Nothing calls it yet. Go ahead with every change, the one to the
architecture test included, without asking me to confirm.
