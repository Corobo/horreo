# Contributing

## Setup

After cloning, enable the versioned git hooks:

```bash
git config core.hooksPath .githooks
```

The `commit-msg` hook rejects commit messages that carry AI attribution
trailers. The same rule is checked on the whole history in CI.

## Conventions

- Everything committed is written in English.
- Commits are small and atomic and follow
  [Conventional Commits](https://www.conventionalcommits.org/), for example
  `feat(skills): add add-messaging-consumer for java`.
- Commits and pull requests carry no AI attribution of any kind.
- Files shared between skills are edited in `shared/` only and copied into
  each skill by the sync tool. Never edit a synced copy.

## Pull requests

Every change reaches `main` through a pull request with green CI. The
owner merges the pull requests of contributors; when an agent working
for the owner may merge its own is in rule 3 of [AGENTS.md](AGENTS.md).

The rules for agents working in this repository are in
[AGENTS.md](AGENTS.md); they apply to human contributors too.
