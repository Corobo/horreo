# 0008. Self-contained skills kept in sync from a single source

Status: accepted

## Context

Skills share a lot: the conventions, the manifest script, the catalog, the
Java version table. The natural way to share is a common folder that every
skill links to.

That breaks portability. Outside Claude Code, skills are installed by
copying individual folders into the agent's skills directory. A skill that
links to `../../shared/` works in this repository and nowhere else.

## Decision

- A skill folder never references anything outside itself.
  `validate_skills.py` rejects links that leave the folder.
- Shared files have a single source: `shared/` (references and scripts) and
  `catalog/`.
- Each skill lists the shared files it needs in a `shared.txt`.
  `tools/sync_shared.py` copies them into the skill with a
  `synced from …; do not edit` header.
- The copies are committed. `sync_shared.py --check` runs in CI and fails
  if a copy is missing, differs from its source or is no longer declared.

## Consequences

- Any skill folder can be copied alone and works, including its scripts and
  the catalog they validate against.
- Duplicated files in the repository. This is deliberate: the duplication
  is generated, marked and checked, so it cannot drift silently.
- Changing a shared file is a two-step edit (source, then sync). Forgetting
  the second step fails CI with the exact command to run.
- Skills copied at different times can hold different versions of a shared
  file. Each skill carries its own version in its frontmatter for that
  reason.

## Alternatives considered

- **Relative links to a shared folder.** No duplication, but skills stop
  being portable, which is the main reason for choosing an open format
  ([0002](0002-agent-skills-and-claude-code-marketplace.md)).
- **Symbolic links.** They look like a solution in a checkout but are
  dropped or broken by archives, installers and Windows.
- **Copies generated at release time only.** Keeps the repository free of
  duplicates, but then the repository itself is not installable and what
  users get is never what was reviewed and tested.
- **One large skill.** Nothing to share, but far beyond the size at which
  an agent loads and follows a skill reliably.
