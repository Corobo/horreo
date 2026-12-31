---
description: >-
  A layered counterpart of evals/add-scheduled-jobs/01-expire-orders.md on
  a copy of examples/java-layered-catalog, which has persistence and no
  ShedLock yet, so the lock is set up too. The prompt names the job, what
  it calls, its schedule and its lock, and approves the changes to existing
  files.
plugins: ["../../../../plugins/horreo"]
tags: [add-scheduled-jobs]
max_turns: 80
timeout_seconds: 1800
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Every night at 03:00 UTC, purge the products that are given away. A new
job, PurgeFreeProductsJob, calls a new
ProductService.purgeFreeProducts() method that deletes the products
whose price is 0; running it twice is harmless. Cron schedule, the lock
held for at most 10 minutes, and the default lock (ShedLock).

I approve in advance the changes to existing files (pom.xml,
application.yaml, the application.yaml of the tests, ProductService,
ProductRepository and ArchitectureTest). Go ahead without asking me to confirm.
