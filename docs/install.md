# Installing horreo

horreo is a set of [Agent Skills](https://agentskills.io): one folder per
skill under [plugins/horreo/skills/](../plugins/horreo/skills), each with
a `SKILL.md`. Every folder is self-contained
([ADR 0008](adr/0008-self-contained-skills.md)), so any agent that reads
Agent Skills can use it copied on its own. For Claude Code the repository
is also a plugin marketplace.

Every skill needs Python 3.11 or newer for its scripts (each `SKILL.md`
says how to do the same steps by hand without it). The generated Java
projects need JDK 25 and a container runtime for their tests.

## What has been checked

The paths below were checked against each tool's official documentation
on 2026-11-26. **None of the installs has been run end to end yet**: the
skills were built and verified by following them from their folders,
not through any of these installers. Report what fails in an issue.

| Agent | Checked in the docs | Installed and run |
|---|---|---|
| Claude Code | Yes | No |
| OpenAI Codex | Yes | No |
| GitHub Copilot | Yes | No |
| Cursor | Yes | No |
| Gemini CLI | Yes | No |
| `npx skills` | Yes | No |

## Claude Code

Add the marketplace and install the plugin from a session:

```text
/plugin marketplace add Corobo/horreo
/plugin install horreo@horreo
```

The skills are then called as `/horreo:<skill>`, for example
`/horreo:scaffold-project`, or picked up from what you ask. From a clone
of this repository you can add the local marketplace instead (the path
must start with `./`), or load the plugin for one session only:

```text
/plugin marketplace add ./
```

```bash
claude --plugin-dir ./plugins/horreo
```

The plugin manifests are checked in CI with `claude plugin validate`.
Docs: [Discover plugins](https://code.claude.com/docs/en/discover-plugins),
[Plugins reference](https://code.claude.com/docs/en/plugins/cli-reference).

## Other agents

Copy the skill folders you want (or all of `plugins/horreo/skills/*`)
into the folder your agent reads:

| Agent | In a project | For every project | Docs |
|---|---|---|---|
| OpenAI Codex | `.agents/skills/` | `~/.agents/skills/` | [Build skills](https://learn.chatgpt.com/docs/build-skills) |
| GitHub Copilot | `.github/skills/`, `.claude/skills/` or `.agents/skills/` | `~/.copilot/skills/` or `~/.agents/skills/` | [About agent skills](https://docs.github.com/en/copilot/concepts/agents/about-agent-skills) |
| Cursor | `.agents/skills/` or `.cursor/skills/` | `~/.agents/skills/` or `~/.cursor/skills/` | [Skills](https://cursor.com/docs/context/skills) |
| Gemini CLI | `.gemini/skills/` or `.agents/skills/` | `~/.gemini/skills/` or `~/.agents/skills/` | [Skills](https://geminicli.com/docs/cli/skills/) |
| Claude Code, without the plugin | `.claude/skills/` | `~/.claude/skills/` | [Skills](https://code.claude.com/docs/en/skills) |

For example, for every project in Codex:

```bash
mkdir -p ~/.agents/skills
cp -R plugins/horreo/skills/* ~/.agents/skills/
```

Notes from the docs:

- Copilot reads skills in its CLI, its cloud agent and agent mode in VS
  Code, Visual Studio and JetBrains; which folders work depends on the
  surface and the IDE version.
- The Gemini CLI page says the product was replaced by Antigravity CLI
  for some users in June 2026; the skill folders of Antigravity CLI were
  not checked.

## With `npx skills`

The third-party [skills](https://github.com/vercel-labs/skills)
installer copies skills from a GitHub repository into the folders of the
agents it detects, in the project or, with `-g`, for every project:

```bash
npx skills add Corobo/horreo
```

It asks which skills and agents to install; `--skill <name>` and
`-a <agent>` choose them without asking. Whether it finds the skills
under `plugins/horreo/skills/` on its own has not been checked.
