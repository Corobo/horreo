---
description: >-
  Automates evals/add-github-actions/02-without-dockerfile.md on a copy of
  examples/java-layered-catalog, which has no Dockerfile. The workspace is
  not a git repository, which the prompt says, with the main branch and
  the answer about Dependabot.
plugins: ["../../../../plugins/horreo"]
tags: [add-github-actions]
max_turns: 40
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Set up CI on GitHub Actions. The main branch is `main`, and yes to
Dependabot. This copy is not a git repository yet: write the files
anyway, I will push it as a repository of its own later.

Go ahead without asking me to confirm.
