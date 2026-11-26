#!/usr/bin/env python3
"""Write the catalog tables into the documentation.

Usage:
    catalog_tables.py [--check] [--root DIR]

The compatibility tables in the README and in docs/architecture/ are
generated from catalog/bases.toml and catalog/addons.toml, so they cannot
say something the catalog does not. Each table sits between two markers:

    <!-- catalog:<table>:start -->
    ...generated, do not edit...
    <!-- catalog:<table>:end -->

Tables: `bases` and `addons`. Without --check the tables are rewritten in
place; with --check nothing is written and the exit code is 1 if any
table differs from the catalog.

Exit codes: 0 up to date, 1 stale table (--check), 2 invalid markers.
"""

from __future__ import annotations

import argparse
import os
import re
import sys
import tomllib
from pathlib import Path

DOCUMENTS = ("README.md", "docs/architecture/README.md")
MARKER_RE = re.compile(
    r"(<!-- catalog:(?P<name>[a-z]+):start -->\n)(?P<body>.*?)(<!-- catalog:(?P=name):end -->)",
    re.DOTALL,
)


def _load(root: Path, name: str) -> dict:
    with (root / "catalog" / name).open("rb") as file:
        return tomllib.load(file)


def _code(names) -> str:
    return ", ".join(f"`{name}`" for name in names)


def bases_table(root: Path) -> str:
    bases = _load(root, "bases.toml")["bases"]
    rows = ["| Base | What it is | Variants | Status |", "|---|---|---|---|"]
    for name, base in bases.items():
        if "namings" in base:
            variants = "Namings: " + _code(base["namings"])
        elif "module_bases" in base:
            variants = "Module bases: " + _code(base["module_bases"])
        else:
            variants = "—"
        rows.append(
            f"| [`{name}`](docs/architecture/bases/{name}.md) | {base['description']} | {variants} | {base['status']} |"
        )
    return "\n".join(rows) + "\n"


def addons_table(root: Path) -> str:
    all_bases = list(_load(root, "bases.toml")["bases"])
    addons = _load(root, "addons.toml")["addons"]
    rows = ["| Add-on | What it adds | Requires | Bases | Status |", "|---|---|---|---|---|"]
    for name, addon in addons.items():
        requires = _code(addon["requires"]) or "—"
        supported = addon["supported_bases"]
        bases = "all" if sorted(supported) == sorted(all_bases) else _code(supported) + " only"
        status = f"**{addon['status']}**" if addon["status"] != "stable" else addon["status"]
        rows.append(
            f"| [`{name}`](docs/architecture/addons/{name}.md) | {addon['description']} | {requires} | {bases} | {status} |"
        )
    return "\n".join(rows) + "\n"


TABLES = {"bases": bases_table, "addons": addons_table}


def _relink(table: str, document: Path, root: Path) -> str:
    """Make the links, written from the repository root, relative to the document."""
    def fix(match: re.Match) -> str:
        return "](" + Path(os.path.relpath(root / match.group(1), document.parent)).as_posix() + ")"

    return re.sub(r"\]\((docs/[^)]+)\)", fix, table)


def render(text: str, document: Path, root: Path) -> str:
    def replace(match: re.Match) -> str:
        name = match.group("name")
        if name not in TABLES:
            raise ValueError(f"{document.relative_to(root)}: unknown catalog table '{name}'")
        return match.group(1) + _relink(TABLES[name](root), document, root) + match.group(4)

    return MARKER_RE.sub(replace, text)


def update(root: Path, check: bool) -> list[str]:
    """Rewrite (or, with check, compare) every table; return stale documents."""
    stale = []
    for relative in DOCUMENTS:
        document = root / relative
        if not document.is_file():
            continue
        text = document.read_text(encoding="utf-8")
        rendered = render(text, document, root)
        if rendered != text:
            stale.append(relative)
            if not check:
                document.write_text(rendered, encoding="utf-8")
    return stale


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="fail if a table is stale; write nothing")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    args = parser.parse_args(argv)
    try:
        stale = update(args.root.resolve(), args.check)
    except ValueError as error:
        print(f"catalog tables: {error}", file=sys.stderr)
        return 2
    if args.check and stale:
        for relative in stale:
            print(f"catalog tables: {relative} is stale; run tools/catalog_tables.py", file=sys.stderr)
        return 1
    for relative in stale:
        print(f"catalog tables: updated {relative}")
    print("catalog tables: OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
