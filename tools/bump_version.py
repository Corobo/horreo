#!/usr/bin/env python3
"""Change a pinned Java version everywhere it must agree.

Usage:
    bump_version.py COMPONENT VERSION [--dry-run] [--root DIR]

COMPONENT is a row of shared/references/java/versions.md, for example
"OpenAPI Generator". The tool rewrites that row and every place pinned to
the old version: the example poms and wrappers, the scaffold templates,
the skill references and shared/references. Synced copies are never
edited; sync_shared.py rewrites them afterwards. Pins to other versions
(a legacy project an upgrade starts from, say) are left alone. Mentions
of the old version in prose (evals, docs, references) are listed for a
person to review, never rewritten.

Look the new version up in its official source first (AGENTS.md rule 4),
then update the "Last verified" line of versions.md by hand, build the
examples and run tools/check.sh.

Exit codes: 0 done (or nothing to do), 2 unknown component or bad version.
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

import sync_shared
from version_locations import COMPONENTS, VERSIONS, candidate_files

VERSION_RE = re.compile(r"^\d+(\.\d+)+([.-][\w.-]+)?$")


class BumpError(Exception):
    pass


def row_pattern(component: str) -> re.Pattern:
    return re.compile(rf"^(\| {re.escape(component)} \| )([^|]+?)( \|)", re.MULTILINE)


def current_version(root: Path, component: str) -> str:
    match = row_pattern(component).search((root / VERSIONS).read_text(encoding="utf-8"))
    if not match:
        raise BumpError(f"'{component}' has no row in {VERSIONS}")
    return match.group(2)


def replace_pins(text: str, pattern: re.Pattern, old: str, new: str) -> str:
    """Replace the version group of every match that pins `old`."""
    pieces, last = [], 0
    for match in pattern.finditer(text):
        if match.group(1) != old:
            continue
        start, end = match.span(1)
        pieces += [text[last:start], new]
        last = end
    return "".join(pieces) + text[last:] if pieces else text


def prose_files(root: Path) -> list[Path]:
    files = [root / "README.md"] + candidate_files(root)
    for directory in ("evals", "docs"):
        files += sorted((root / directory).rglob("*.md"))
    return [path for path in files if path.is_file()]


def leftover_mentions(root: Path, old: str, edits: dict[Path, str]) -> list[str]:
    """Lines that still name the old version once the edits are applied."""
    mention = re.compile(rf"(?<![\w.]){re.escape(old)}(?![\w])")
    found = []
    for path in prose_files(root):
        text = edits.get(path, path.read_text(encoding="utf-8"))
        for number, line in enumerate(text.splitlines(), start=1):
            if mention.search(line):
                found.append(f"{path.relative_to(root)}:{number}: {line.strip()}")
    return found


def bump(root: Path, component: str, new: str, dry_run: bool) -> tuple[list[str], list[str]]:
    """Return the repository-relative files changed (or that would change) and the mentions left to review."""
    if component not in COMPONENTS:
        known = ", ".join(sorted(COMPONENTS))
        raise BumpError(f"unknown component '{component}'; known: {known}")
    if not VERSION_RE.match(new):
        raise BumpError(f"'{new}' does not look like a version")
    old = current_version(root, component)
    if old == new:
        return [], []

    edits: dict[Path, str] = {}
    versions = root / VERSIONS
    edits[versions] = row_pattern(component).sub(rf"\g<1>{new}\g<3>", versions.read_text(encoding="utf-8"), count=1)
    for path in candidate_files(root):
        text = edits.get(path, path.read_text(encoding="utf-8"))
        updated = text
        for pattern in COMPONENTS[component]:
            updated = replace_pins(updated, pattern, old, new)
        if updated != text:
            edits[path] = updated

    leftovers = leftover_mentions(root, old, edits)
    if not dry_run:
        for path, text in edits.items():
            path.write_text(text, encoding="utf-8")
        sync_shared.sync(root, check=False)
    return sorted(str(path.relative_to(root)) for path in edits), leftovers


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("component", help='a row of versions.md, for example "OpenAPI Generator"')
    parser.add_argument("version", help="the new version")
    parser.add_argument("--dry-run", action="store_true", help="list the files without writing")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    args = parser.parse_args(argv)

    root = args.root.resolve()
    try:
        old = current_version(root, args.component) if args.component in COMPONENTS else None
        changed, leftovers = bump(root, args.component, args.version, args.dry_run)
    except BumpError as error:
        print(f"error: {error}", file=sys.stderr)
        return 2

    if not changed:
        print(f"bump: {args.component} is already {args.version}")
        return 0
    verb = "would change" if args.dry_run else "changed"
    print(f"bump: {args.component} {old} -> {args.version}; {verb} {len(changed)} file(s):")
    for path in changed:
        print(f"  {path}")
    if leftovers:
        print("Still naming the old version; review by hand:")
        for line in leftovers:
            print(f"  {line}")
    if not args.dry_run:
        print("Synced copies rewritten. Next: update 'Last verified' in versions.md, build the examples, run tools/check.sh.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
