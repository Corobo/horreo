# 0002. Agent Skills format packaged as a Claude Code marketplace

Status: accepted

## Context

The instructions have to be usable from more than one coding agent, and
they have to be easy to install. Formats tied to one tool (custom commands,
rule files, tool-specific prompts) would mean maintaining several copies of
the same content.

## Decision

Write every skill in the open **Agent Skills** format
([agentskills.io](https://agentskills.io/specification)): a folder with a
`SKILL.md` (frontmatter plus instructions) and optional `references/`,
`assets/` and `scripts/`.

Package the same folders as a **Claude Code plugin marketplace**: the
repository root holds `.claude-plugin/marketplace.json`, which points at one
plugin in `plugins/horreo/`. In Claude Code the skills are namespaced as
`horreo:<skill-name>`.

Other agents consume the skill folders directly; the supported installation
paths are documented per agent.

## Consequences

- One source for every agent. The marketplace adds two small JSON files and
  no duplication.
- Skill names carry no prefix; the plugin provides the namespace.
- Only features of the open specification can be relied on. Tool-specific
  frontmatter is avoided so a skill behaves the same everywhere.
- The specification keeps `SKILL.md` under 500 lines, which forces detail
  into `references/` and keeps the language-agnostic flow readable.
- Skills must be self-contained, because other agents copy single folders
  (see [0008](0008-self-contained-skills.md)).

## Alternatives considered

- **Claude Code plugin only**, using commands and plugin-specific features.
  Richer integration, but locked to one agent.
- **A plugin per skill family.** Finer-grained installation, but the skills
  share a manifest and conventions and are designed to be used together.
- **An MCP server exposing generators as tools.** Deterministic and
  agent-neutral, but it moves the knowledge into code and loses what an
  agent does well: adapting to the project in front of it
  (see [0003](0003-hybrid-code-generation.md)).
