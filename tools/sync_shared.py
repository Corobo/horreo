#!/usr/bin/env python3
"""Copy shared files into every skill that declares them.

Usage:
    sync_shared.py [--check] [--root DIR]

Skills must work when copied alone, so they cannot link to shared/ or
catalog/. Each skill lists the shared files it needs in a `shared.txt`
(one repository-relative path per line, `#` for comments) and this tool
copies them in, adding a "synced from" header:

    shared/references/<path>  ->  <skill>/references/<path>
    shared/scripts/<path>     ->  <skill>/scripts/<path>
    catalog/<path>            ->  <skill>/assets/catalog/<path>

Without --check the copies are written and stale ones removed. With --check
nothing is written and the exit code is 1 if any copy differs from its
source, is missing, or is no longer declared.

Exit codes: 0 in sync, 1 drift found (--check), 2 invalid declaration.
"""

from __future__ import annotations

import argparse
import shutil
import sys
from pathlib import Path

SKILL_ROOTS = ("plugins/horreo/skills",)
DECLARATION = "shared.txt"
MARKER = "synced from "
MAPPINGS = (
    ("shared/references/", "references/"),
    ("shared/scripts/", "scripts/"),
    ("catalog/", "assets/catalog/"),
)
HASH_COMMENT = {".py", ".toml", ".sh", ".yaml", ".yml", ".txt"}
HTML_COMMENT = {".md"}


class SyncError(Exception):
    pass


def header_for(source: str) -> str:
    suffix = Path(source).suffix
    notice = f"{MARKER}{source}; do not edit"
    if suffix in HTML_COMMENT:
        return f"<!-- {notice} -->\n"
    if suffix in HASH_COMMENT:
        return f"# {notice}\n"
    raise SyncError(f"{source}: no comment syntax known for '{suffix}' files")


def with_header(source: str, content: str) -> str:
    header = header_for(source)
    if content.startswith("#!"):
        shebang, _, rest = content.partition("\n")
        return f"{shebang}\n{header}{rest}"
    return header + content


def destination_for(source: str) -> str:
    for prefix, target in MAPPINGS:
        if source.startswith(prefix):
            return target + source[len(prefix):]
    allowed = ", ".join(prefix for prefix, _ in MAPPINGS)
    raise SyncError(f"{source}: only files under {allowed} can be shared")


def declared_sources(skill: Path) -> list[str]:
    declaration = skill / DECLARATION
    if not declaration.is_file():
        return []
    lines = (line.split("#", 1)[0].strip() for line in declaration.read_text(encoding="utf-8").splitlines())
    return [line for line in lines if line]


def expected_copies(root: Path, skill: Path) -> dict[Path, tuple[Path, str]]:
    """Map each destination file to (source path, expected content)."""
    copies: dict[Path, tuple[Path, str]] = {}
    for source in declared_sources(skill):
        source_path = root / source
        if not source_path.is_file():
            raise SyncError(f"{skill.name}/{DECLARATION}: '{source}' does not exist")
        destination = skill / destination_for(source)
        copies[destination] = (source_path, with_header(source, source_path.read_text(encoding="utf-8")))
    return copies


def synced_files(skill: Path) -> list[Path]:
    """Files in the skill that carry the synced marker in their first lines."""
    found = []
    for path in sorted(skill.rglob("*")):
        if not path.is_file() or path.name == DECLARATION:
            continue
        try:
            with path.open(encoding="utf-8") as handle:
                head = handle.readline() + handle.readline()
        except UnicodeDecodeError:
            continue
        if MARKER in head and "do not edit" in head:
            found.append(path)
    return found


def skills(root: Path) -> list[Path]:
    found = []
    for skill_root in SKILL_ROOTS:
        directory = root / skill_root
        if directory.is_dir():
            found += [path for path in sorted(directory.iterdir()) if path.is_dir()]
    return found


def sync(root: Path, check: bool) -> list[str]:
    """Bring every skill in sync and return what differed (or was changed)."""
    changes: list[str] = []
    for skill in skills(root):
        copies = expected_copies(root, skill)
        for destination, (source_path, content) in copies.items():
            relative = destination.relative_to(root)
            if not destination.is_file():
                changes.append(f"missing  {relative}")
            elif destination.read_text(encoding="utf-8") != content:
                changes.append(f"differs  {relative}")
            else:
                continue
            if not check:
                destination.parent.mkdir(parents=True, exist_ok=True)
                destination.write_text(content, encoding="utf-8")
                shutil.copymode(source_path, destination)
        for stale in synced_files(skill):
            if stale not in copies:
                changes.append(f"stale    {stale.relative_to(root)}")
                if not check:
                    stale.unlink()
    return changes


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="report drift without writing")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    args = parser.parse_args(argv)

    try:
        changes = sync(args.root.resolve(), args.check)
    except SyncError as error:
        print(f"error: {error}", file=sys.stderr)
        return 2

    for change in changes:
        print(change, file=sys.stderr if args.check else sys.stdout)
    if args.check and changes:
        print("sync: drift found; run tools/sync_shared.py and commit the result", file=sys.stderr)
        return 1
    print("sync: OK" if not changes else f"sync: updated {len(changes)} file(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
