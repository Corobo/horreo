# 0004. TOML manifest and standard-library Python scripts

Status: accepted

## Context

The manifest is read by people, by agents and by scripts. The scripts ship
inside each skill and run on whatever machine the agent is working on, so
anything they need beyond the interpreter is an installation step that can
fail in the middle of a task.

## Decision

- The manifest is **TOML**.
- Scripts are **Python 3.11+ using only the standard library**.

Python 3.11 added `tomllib`, so the manifest and the catalog can be read
with no dependencies. The standard library has no TOML writer, so scripts
never rewrite the manifest: `add-addon` appends a new table as text and
validates the result before writing.

Every `SKILL.md` also describes how to do the same steps by hand, so a
skill still works where Python is missing or too old.

## Consequences

- No virtual environment, no `pip install`, no lock file to maintain.
- Appending instead of rewriting preserves the user's comments and
  formatting, which a parse-and-serialise round trip would lose.
- Updates are limited to what can be appended safely. Changing an existing
  value is done by the agent editing the file, followed by `validate`.
- Python older than 3.11 is not supported; the scripts say so and exit
  rather than failing on an import. CI runs the tests on 3.11 and on the
  latest release.
- TOML comments let the catalog explain itself where it is read.

## Alternatives considered

- **YAML.** Familiar, but it needs a third-party parser in Python and has
  well-known typing surprises (`no`, `1.10`).
- **JSON.** Parsed everywhere, but it has no comments and is unpleasant to
  edit by hand.
- **Scripts in the project's own language** (Java via JBang). No Python
  requirement for a Java team, but a different toolchain per language and a
  slower start; the scripts would stop being shared across languages.
- **Shell scripts.** Present everywhere on Unix, but poor at parsing
  structured data and not portable to Windows.
