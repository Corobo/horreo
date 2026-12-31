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
3. **Never push to `main`.** Every change goes on a branch and reaches
   `main` through a pull request. An agent working for the owner merges
   its own pull requests, on two conditions: the CI of the final commit
   passed and its logs were read, not only its colour; and an agent that
   did not write the change reviewed it and its findings are settled. The
   `main` ruleset asks for an approving review that the author's account
   cannot give, so the agent merges with the owner's bypass
   (`gh pr merge <n> --merge --admin`), only when both conditions hold.
   Every pull request should start `repo-checks`: if none ran, find out
   why first. One that really starts no workflow needs the review and,
   in its description, what was run locally. Everyone else's pull
   requests are merged by the owner. Never change the repository
   visibility, its branch protection or its rulesets, never create or
   rename the remote, and never force-push.
4. **Versions are verified, not remembered.** Before pinning any dependency,
   plugin or GitHub Action, look up the latest stable release in its official
   source. Versions live in `shared/references/java/versions.md` and in the
   `pom.xml` files under `examples/`. Changing one that is already in the
   tables of `versions.md` is the owner's decision, after analysing its
   stability and its compatibility with the other libraries. Dependabot
   pull requests are not a reason by themselves, and are left alone.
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
9. **Stop and ask the owner** before breaking existing `horreo.toml`
   files or generated projects, removing or renaming a skill, changing a
   version of the tables (rule 4), publishing a release, or anything about
   the licence, accounts, credentials or payments. An agent working for
   the owner does not wait for a confirmation for anything else these
   rules allow; what they forbid stays forbidden.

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

Run everything with one command (Python 3.11 or newer):

```bash
tools/check.sh
```

CI runs the same script. It covers:

| Check | Command |
|---|---|
| Tool tests | `python3 -m unittest discover -s tools/tests` |
| Skill format | `python3 tools/validate_skills.py` |
| Shared files in sync | `python3 tools/sync_shared.py --check` |
| Catalog consistency | `python3 shared/scripts/horreo_manifest.py check-catalog` |
| Example manifests | `python3 shared/scripts/horreo_manifest.py validate --manifest examples/<name>/horreo.toml` |
| Catalog tables in docs | `python3 tools/catalog_tables.py --check` |
| Markdown links | `python3 tools/check_links.py` |
| JSON files | `python3 -m json.tool <file>` |
| Commit attribution | `tools/check_no_ai_attribution.sh` |

One check is **not** part of `tools/check.sh`, because it needs the network
and depends on other people's servers:

| Check | Command |
|---|---|
| External links and GitHub Actions versions | `python3 tools/check_external.py` |

It fetches every external link of the tracked Markdown files and compares
each pinned GitHub Action with the major version of its latest release.
The `weekly-external-checks` workflow runs it every Monday and on demand
(`gh workflow run weekly-external-checks.yml`); it fails when a link is
broken or an action has a newer major. Run it by hand after adding
external links or before a release. The exclusions are listed at the top
of the script.

After editing anything under `shared/` or `catalog/`, run
`python3 tools/sync_shared.py` and commit the updated copies. After
editing `catalog/`, also run `python3 tools/catalog_tables.py` to
rewrite the compatibility tables in the documentation.

The triggering evals under `evals/triggering/` are rendered from
`evals/triggering/cases.toml`: after editing it, run
`python3 tools/triggering_cases.py` and commit the rewritten cases.

To change a pinned Java version, verify it and get the owner's decision
(rule 4), then run
`python3 tools/bump_version.py "<component>" <version>`. It rewrites the
row in `versions.md`, the templates, the references and the example
`pom.xml` files in one go, re-syncs the copies and lists any mention in
prose left to review. A dependency update merged alone fails
`test_versions.py`.

Every notable change (skills, catalog, manifest, tooling) gets a line under
`## [Unreleased]` in `CHANGELOG.md`.

To release, turn `## [Unreleased]` into `## [X.Y.Z] - date` with its
link, and set the same version in
`plugins/horreo/.claude-plugin/plugin.json` and in `HORREO_VERSION` of
`shared/scripts/horreo_manifest.py` (then sync). `test_release.py` fails
while they differ. The tag `vX.Y.Z` goes on the merge commit in `main`.

Work is finished only when all checks pass locally.
