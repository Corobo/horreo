#!/usr/bin/env python3
"""Validate every skill in the repository against the horreo conventions.

Usage:
    validate_skills.py [--root DIR]

Distributed skills (plugins/horreo/skills/) must follow the Agent Skills
specification and the repository's own format:
- SKILL.md with frontmatter: `name` equal to the folder name, `description`
  of at most 1024 characters, `license: Apache-2.0`, `metadata.version`
- body under 500 lines with the required sections
- relative links that resolve and never leave the skill folder
- no file that is empty or holds only whitespace

Internal skills (.claude/skills/) are not distributed, so only the
frontmatter basics, the body length and the empty files are checked.

Frontmatter is parsed with a deliberately small YAML subset (scalars and one
level of nested mapping) to stay within the standard library. Anything else
is reported as unsupported rather than guessed.
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from mdlinks import broken_links  # noqa: E402

DISTRIBUTED_ROOT = "plugins/horreo/skills"
INTERNAL_ROOT = ".claude/skills"

NAME_RE = re.compile(r"^[a-z0-9]+(-[a-z0-9]+)*$")
VERSION_RE = re.compile(r"^\d+\.\d+\.\d+$")
KEY_RE = re.compile(r"^([A-Za-z][A-Za-z0-9_-]*):(?:\s+(.*))?$")
MAX_NAME = 64
MAX_DESCRIPTION = 1024
MAX_BODY_LINES = 500
LICENSE = "Apache-2.0"
ALLOWED_KEYS = {"name", "description", "license", "compatibility", "metadata", "allowed-tools"}
REQUIRED_SECTIONS = (
    "When to use",
    "Preconditions",
    "Inputs",
    "Steps",
    "Safety",
    "Verification",
    "Finish",
)


class FrontmatterError(Exception):
    pass


def _scalar(raw: str) -> str:
    value = raw.strip()
    if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
        return value[1:-1]
    if value[:1] in ("|", ">", "[", "{", "&", "*"):
        raise FrontmatterError(f"unsupported YAML value: {value[:20]!r} (use a single-line scalar)")
    return value


def split_frontmatter(text: str) -> tuple[dict, list[str]]:
    """Return (frontmatter, body lines) of a SKILL.md."""
    lines = text.splitlines()
    if not lines or lines[0].strip() != "---":
        raise FrontmatterError("SKILL.md must start with a '---' frontmatter block")
    try:
        end = next(index for index, line in enumerate(lines[1:], start=1) if line.strip() == "---")
    except StopIteration:
        raise FrontmatterError("frontmatter block is not closed with '---'") from None

    data: dict = {}
    parent: str | None = None
    for line in lines[1:end]:
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        match = KEY_RE.match(line.strip())
        if match is None:
            raise FrontmatterError(f"unsupported frontmatter line: {line!r}")
        key, raw = match.group(1), match.group(2)
        if line[0] in " \t":
            if parent is None:
                raise FrontmatterError(f"unexpected indentation: {line!r}")
            if raw is None:
                raise FrontmatterError(f"only one level of nesting is supported: {line!r}")
            data[parent][key] = _scalar(raw)
        elif raw is None or not raw.strip():
            parent = key
            data[key] = {}
        else:
            parent = None
            data[key] = _scalar(raw)
    return data, lines[end + 1:]


def _check_frontmatter(skill: Path, data: dict, distributed: bool) -> list[str]:
    errors: list[str] = []
    for key in sorted(set(data) - ALLOWED_KEYS):
        errors.append(f"unknown frontmatter key '{key}'")

    name = data.get("name")
    if not isinstance(name, str) or not name:
        errors.append("missing 'name'")
    else:
        if len(name) > MAX_NAME or not NAME_RE.match(name):
            errors.append(f"name '{name}' must be 1-{MAX_NAME} lowercase letters, digits and single hyphens")
        if name != skill.name:
            errors.append(f"name '{name}' must equal the folder name '{skill.name}'")

    description = data.get("description")
    if not isinstance(description, str) or not description:
        errors.append("missing 'description'")
    elif len(description) > MAX_DESCRIPTION:
        errors.append(f"description has {len(description)} characters (maximum {MAX_DESCRIPTION})")

    if distributed:
        if data.get("license") != LICENSE:
            errors.append(f"license must be '{LICENSE}'")
        metadata = data.get("metadata")
        version = metadata.get("version") if isinstance(metadata, dict) else None
        if not isinstance(version, str) or not VERSION_RE.match(version):
            errors.append("metadata.version must be a quoted semantic version such as \"0.1.0\"")
    return errors


def _check_sections(body: list[str]) -> list[str]:
    headings = [line[3:].strip().lower() for line in body if line.startswith("## ")]
    return [
        f"missing section '## {section}'"
        for section in REQUIRED_SECTIONS
        if not any(heading.startswith(section.lower()) for heading in headings)
    ]


def _check_empty_files(skill: Path) -> list[str]:
    return [
        f"file '{path.relative_to(skill).as_posix()}' is empty"
        for path in sorted(skill.rglob("*"))
        if path.is_file() and not path.read_bytes().strip()
    ]


def validate_skill(skill: Path, distributed: bool) -> list[str]:
    """Return the problems of one skill folder, each prefixed with its name."""
    skill_file = skill / "SKILL.md"
    if not skill_file.is_file():
        return [f"{skill.name}: SKILL.md not found"]

    errors: list[str] = []
    try:
        data, body = split_frontmatter(skill_file.read_text(encoding="utf-8"))
    except FrontmatterError as error:
        return [f"{skill.name}: {error}"]

    errors += _check_frontmatter(skill, data, distributed)
    if len(body) >= MAX_BODY_LINES:
        errors.append(f"body has {len(body)} lines (must be under {MAX_BODY_LINES}); move detail to references/")
    errors += _check_empty_files(skill)
    if distributed:
        errors += _check_sections(body)
        documents = [skill_file, *sorted((skill / "references").rglob("*.md"))]
        for document in documents:
            errors += broken_links(document, boundary=skill)
    return [f"{skill.name}: {error}" for error in errors]


def validate_all(root: Path) -> tuple[int, list[str]]:
    count = 0
    errors: list[str] = []
    for relative, distributed in ((DISTRIBUTED_ROOT, True), (INTERNAL_ROOT, False)):
        directory = root / relative
        if not directory.is_dir():
            continue
        for skill in sorted(path for path in directory.iterdir() if path.is_dir()):
            count += 1
            errors += validate_skill(skill, distributed)
    return count, errors


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    args = parser.parse_args(argv)

    count, errors = validate_all(args.root.resolve())
    for error in errors:
        print(error, file=sys.stderr)
    if errors:
        print(f"skills: {len(errors)} problem(s) in {count} skill(s)", file=sys.stderr)
        return 1
    print(f"skills: OK ({count} skills)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
