#!/usr/bin/env python3
"""Check that relative links in the repository's Markdown files resolve.

Usage:
    check_links.py [--root DIR]

External links are not fetched: the check must be deterministic and work
offline. Template files under a skill's assets/ are skipped because their
links contain placeholders.
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from mdlinks import broken_links  # noqa: E402

SKIPPED_DIRS = {".git", "target", "node_modules", "__pycache__", "assets"}


def markdown_files(root: Path):
    for path in sorted(root.rglob("*.md")):
        if not SKIPPED_DIRS.intersection(path.relative_to(root).parts[:-1]):
            yield path


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    args = parser.parse_args(argv)

    files = list(markdown_files(args.root))
    problems = [problem for path in files for problem in broken_links(path)]
    for problem in problems:
        print(problem, file=sys.stderr)
    if problems:
        print(f"links: {len(problems)} broken link(s)", file=sys.stderr)
        return 1
    print(f"links: OK ({len(files)} files)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
