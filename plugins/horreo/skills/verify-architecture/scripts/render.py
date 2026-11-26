#!/usr/bin/env python3
# synced from shared/scripts/render.py; do not edit
"""Render a template file or directory into a project.

Usage:
    render.py SOURCE DEST [--manifest PATH] [--vars-file FILE[:TABLE]]
                          [--var NAME=VALUE ...] [--dry-run] [--force]

SOURCE is a template file or a directory of templates; DEST is the target
file or directory. `{{name}}` placeholders are replaced in file contents and
in file and directory names.

Variables come from the manifest (projectName, group, basePackage and the
language version, for example javaVersion), from --vars-file and from
--var. On a name clash --var wins, then the vars file, then the manifest.
A vars file is TOML with string values; `FILE:TABLE` reads one table of it.
Its values may use placeholders for manifest and --var variables and for
entries defined before them, for example
`domainPackage = "{{basePackage}}.domain"`.

Every variable holding a dotted package also gets a `<name>Path` twin with
slashes, so `{{basePackagePath}}` in a directory name expands to
`com/acme/orders`. File permissions of the templates are kept.

Safety:
- Existing files are never overwritten unless --force is given; they are
  reported as skipped.
- Nothing is written if any template uses an unknown placeholder.

Only `{{name}}` with a plain identifier and no spaces is a placeholder, and
never when preceded by `$`, so GitHub Actions `${{ ... }}` expressions pass
through untouched.

Exit codes: 0 success, 1 unknown placeholders, 2 usage or input error.
Standard library only. Needs Python 3.11+ for tomllib.
"""

from __future__ import annotations

import argparse
import re
import shutil
import sys
from pathlib import Path

if sys.version_info < (3, 11):
    sys.exit("render.py needs Python 3.11 or newer (it uses tomllib).")

import tomllib

PLACEHOLDER_RE = re.compile(r"(?<!\$)\{\{([A-Za-z][A-Za-z0-9]*)\}\}")
PACKAGE_RE = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)+$")
VAR_NAME_RE = re.compile(r"^[A-Za-z][A-Za-z0-9]*$")


class RenderError(Exception):
    """Usage or input problem."""


class UnknownPlaceholders(RenderError):
    """A template uses placeholders no variable provides."""


def manifest_variables(manifest: dict) -> dict[str, str]:
    """Variables every template can rely on, taken from horreo.toml."""
    variables: dict[str, str] = {}
    project = manifest.get("project", {})
    for key, name in (("name", "projectName"), ("group", "group"), ("base-package", "basePackage")):
        if key in project:
            variables[name] = str(project[key])
    stack = manifest.get("stack", {})
    language = stack.get("language")
    if language and language in stack:
        variables[f"{language}Version"] = str(stack[language])
    return variables


def with_path_twins(variables: dict[str, str]) -> dict[str, str]:
    result = dict(variables)
    for name, value in variables.items():
        if PACKAGE_RE.match(value):
            result.setdefault(f"{name}Path", value.replace(".", "/"))
    return result


def substitute(text: str, variables: dict[str, str], missing: set[str]) -> str:
    def replace(match: re.Match) -> str:
        name = match.group(1)
        if name not in variables:
            missing.add(name)
            return match.group(0)
        return variables[name]

    return PLACEHOLDER_RE.sub(replace, text)


def plan(source: Path, dest: Path, variables: dict[str, str]):
    """Return (operations, unknown placeholders by template).

    An operation is (template path, target path, content as bytes).
    """
    if source.is_file():
        templates = [(source, None)]
    elif source.is_dir():
        templates = [(path, path.relative_to(source)) for path in sorted(source.rglob("*")) if path.is_file()]
    else:
        raise RenderError(f"{source}: template not found")

    operations: list[tuple[Path, Path, bytes]] = []
    unknown: dict[str, set[str]] = {}
    for template, relative in templates:
        missing: set[str] = set()
        target = dest if relative is None else dest / substitute(relative.as_posix(), variables, missing)
        raw = template.read_bytes()
        try:
            content = substitute(raw.decode("utf-8"), variables, missing).encode("utf-8")
        except UnicodeDecodeError:
            content = raw  # binary files are copied as they are
        if missing:
            unknown[str(template)] = missing
        operations.append((template, target, content))
    return operations, unknown


def render(source: Path, dest: Path, variables: dict[str, str], force: bool = False, dry_run: bool = False):
    """Render and return (created, skipped) target paths.

    Raises UnknownPlaceholders before writing anything if one is unknown.
    """
    operations, unknown = plan(source, dest, variables)
    if unknown:
        details = "; ".join(f"{path}: {', '.join(sorted(names))}" for path, names in sorted(unknown.items()))
        raise UnknownPlaceholders(f"unknown placeholders ({details})")

    created: list[Path] = []
    skipped: list[Path] = []
    for template, target, content in operations:
        if target.exists() and not force:
            skipped.append(target)
            continue
        if not dry_run:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(content)
            shutil.copymode(template, target)
        created.append(target)
    return created, skipped


def file_variables(spec: str, variables: dict[str, str]) -> dict[str, str]:
    """Read variables from `FILE` or `FILE:TABLE`, resolving placeholders in order."""
    file_name, _, table = spec.partition(":")
    try:
        with open(file_name, "rb") as handle:
            data = tomllib.load(handle)
    except (OSError, tomllib.TOMLDecodeError) as error:
        raise RenderError(f"{file_name}: {error}") from None
    if table:
        if not isinstance(data.get(table), dict):
            raise RenderError(f"{file_name}: no table '{table}' (found: {', '.join(data) or 'none'})")
        data = data[table]

    known = dict(variables)
    loaded: dict[str, str] = {}
    for name, value in data.items():
        if not VAR_NAME_RE.match(name) or not isinstance(value, str):
            raise RenderError(f"{file_name}: '{name}' must be an alphanumeric name with a string value")
        missing: set[str] = set()
        loaded[name] = known[name] = substitute(value, with_path_twins(known), missing)
        if missing:
            raise RenderError(f"{file_name}: '{name}' uses unknown variables: {', '.join(sorted(missing))}")
    return loaded


def parse_variables(assignments: list[str]) -> dict[str, str]:
    variables: dict[str, str] = {}
    for assignment in assignments:
        name, separator, value = assignment.partition("=")
        if not separator or not VAR_NAME_RE.match(name):
            raise RenderError(f"--var expects NAME=VALUE with an alphanumeric NAME, got {assignment!r}")
        variables[name] = value
    return variables


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Render a template file or directory into a project.")
    parser.add_argument("source", type=Path)
    parser.add_argument("dest", type=Path)
    parser.add_argument("--manifest", type=Path, help="horreo.toml to take variables from")
    parser.add_argument("--vars-file", metavar="FILE[:TABLE]", help="TOML file (or one table of it) with variables")
    parser.add_argument("--var", action="append", default=[], metavar="NAME=VALUE", dest="assignments")
    parser.add_argument("--dry-run", action="store_true", help="report what would be written")
    parser.add_argument("--force", action="store_true", help="overwrite existing files")
    args = parser.parse_args(argv)

    try:
        variables: dict[str, str] = {}
        if args.manifest:
            try:
                with args.manifest.open("rb") as handle:
                    variables.update(manifest_variables(tomllib.load(handle)))
            except (OSError, tomllib.TOMLDecodeError) as error:
                raise RenderError(f"{args.manifest}: {error}") from None
        explicit = parse_variables(args.assignments)
        variables.update(explicit)
        if args.vars_file:
            variables.update(file_variables(args.vars_file, variables))
            variables.update(explicit)
        variables = with_path_twins(variables)
        created, skipped = render(args.source, args.dest, variables, args.force, args.dry_run)
    except UnknownPlaceholders as error:
        print(f"error: {error}", file=sys.stderr)
        return 1
    except RenderError as error:
        print(f"error: {error}", file=sys.stderr)
        return 2

    verb = "would create" if args.dry_run else "created"
    for path in created:
        print(f"{verb} {path}")
    for path in skipped:
        print(f"skipped {path} (exists; use --force to overwrite)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
