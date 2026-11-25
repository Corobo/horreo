# Instructions for agents working in this repository

horreo is a public repository of Agent Skills that automate the mechanical
work of a backend project: scaffolding, applying an architecture, adding
capabilities and generating individual pieces. These rules apply to any
agent (or person) changing the repository itself.

## Non-negotiable rules

1. **No AI attribution, anywhere.** Commit messages and pull request
   descriptions must never contain `Co-Authored-By:`,
   `Generated with [Claude Code]`, `Claude-Session:` or any other
   attribution to an AI tool. The only author is the git identity already
   configured by the repository owner: never change it and never invent one.
   This is enforced by `.claude/settings.json`, the `.githooks/commit-msg`
   hook and the `no-ai-attribution` CI workflow.
2. **English only** for everything committed: code, skills, docs and commit
   messages.
3. **Never change the repository visibility**, never create or rename the
   remote, and never force-push to `main`.
4. **Versions are verified, not remembered.** Before pinning any dependency,
   plugin or GitHub Action, look up the latest stable release in its official
   source. Versions live in `shared/references/java/versions.md` and in the
   `pom.xml` files under `examples/`.
5. **Do not invent personal data** (profile URLs, emails, usernames). Leave a
   visible `TODO(adrian)` instead.
6. **Nothing is done until it is verified.** Run the checks below before
   calling work finished, and never report something as working if it was
   not executed.
7. **Skills are self-contained.** A skill folder must work when copied alone
   into any agent's skills directory. It never references files outside its
   own folder. Shared files are edited in `shared/` and copied into skills
   with `tools/sync_shared.py`; never edit a synced copy.
8. **Small, atomic commits** using Conventional Commits, for example
   `feat(skills): add add-messaging-consumer for java`.

## Setup after cloning

```bash
git config core.hooksPath .githooks
```

## Repository layout

| Path | Purpose |
|---|---|
| `plugins/horreo/skills/` | Distributed skills, one folder each |
| `shared/` | Single source of files shared by several skills |
| `catalog/` | Bases and add-ons with their compatibility rules |
| `schemas/` | Specification of the `horreo.toml` manifest |
| `tools/` | Repository tooling (sync, validation) and its tests |
| `examples/` | Projects generated with the skills, verified in CI |
| `evals/` | Test cases per skill |
| `docs/` | ADRs, architecture pages and installation guide |
| `.claude/skills/` | Internal skills for working on this repository (not distributed) |

## Checks

The commands for each check are added to this section as the tooling lands.
A phase is closed only when all of them pass locally.
