#!/usr/bin/env python3
# synced from shared/scripts/horreo_diagram.py; do not edit
"""Draw the architecture of a horreo project as a Mermaid flowchart.

Usage:
    horreo_diagram.py [--root DIR] [--manifest PATH] [--catalog DIR]

Prints the body of a Mermaid `flowchart` (without the code fence) for the
base in the manifest, drawn from the packages that exist in the code:

- hexagonal: the inbound adapters, ports, use cases, domain and outbound
  adapters, with arrows pointing the way dependencies are allowed to go;
- layered: the layers that exist, top to bottom;
- vertical-slice: one node per feature and per shared concept, with an
  arrow from a feature to each shared concept it imports;
- modular-monolith: one node per module (with its base) and the shared
  module, with an arrow from a module to each module it imports.

Packages outside the places the base defines are shown in one node, so
the diagram does not hide code that does not fit. Arrows mean "depends
on". Exits 1 if the manifest cannot be read or its
base is not one of these.
"""

from __future__ import annotations

import argparse
import re
import sys
import tomllib
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import horreo_detect as detect_tools  # noqa: E402

IMPORT_RE = re.compile(r"^\s*import\s+(?:static\s+)?([\w.]+)\s*;", re.MULTILINE)
LAYERS = ("controller", "service", "repository", "model")


def _id(*parts: str) -> str:
    return "_".join(re.sub(r"\W", "_", part) for part in parts)


def _children(rel: set[str], prefix: str) -> list[str]:
    """Direct sub-package names under prefix (relative package names)."""
    depth = prefix.count(".") + 1 if prefix else 0
    names = set()
    for package in rel:
        if prefix and not package.startswith(prefix + "."):
            continue
        parts = package.split(".")
        if len(parts) > depth:
            names.add(parts[depth])
    return sorted(names)


def hexagonal(rel: set[str], naming: str, prefix: str = "", indent: str = "    ") -> list[str]:
    roles = detect_tools.HEXAGONAL_NAMINGS[naming]
    p = (prefix + "_") if prefix else ""
    inbound = _children(rel, roles["adapter_in"])
    outbound = _children(rel, roles["adapter_out"])
    lines = [f'{indent}subgraph {p}inbound["Inbound adapters"]']
    lines += [f'{indent}    {_id(p + "in", name)}["{name}"]' for name in inbound] or [f'{indent}    {p}in_none["none yet"]']
    lines += [
        f"{indent}end",
        f'{indent}{p}ports_in["Inbound ports"]',
        f'{indent}{p}use_cases["Use cases"]',
        f'{indent}{p}domain["Domain"]',
        f'{indent}{p}ports_out["Outbound ports"]',
        f'{indent}subgraph {p}outbound["Outbound adapters"]',
    ]
    lines += [f'{indent}    {_id(p + "out", name)}["{name}"]' for name in outbound] or [f'{indent}    {p}out_none["none yet"]']
    lines += [
        f"{indent}end",
        f"{indent}{p}inbound --> {p}ports_in",
        f"{indent}{p}use_cases -- implements --> {p}ports_in",
        f"{indent}{p}use_cases --> {p}ports_out",
        f"{indent}{p}use_cases --> {p}domain",
        f"{indent}{p}ports_in --> {p}domain",
        f"{indent}{p}ports_out --> {p}domain",
        f"{indent}{p}outbound -- implements --> {p}ports_out",
    ]
    return lines


def layered(rel: set[str], prefix: str = "", indent: str = "    ") -> list[str]:
    p = (prefix + "_") if prefix else ""
    present = [layer for layer in LAYERS if detect_tools._under(rel, layer)]
    lines = [f'{indent}{p}{layer}["{layer}"]' for layer in present] or [f'{indent}{p}layers_none["no layers yet"]']
    lines += [f"{indent}{p}{upper} --> {p}{lower}" for upper, lower in zip(present, present[1:])]
    if "service" in present and "model" in present and "repository" in present:
        lines.append(f"{indent}{p}service --> {p}model")
    if "service" in present and detect_tools._under(rel, "client"):
        lines += [f'{indent}{p}client["client"]', f"{indent}{p}service --> {p}client"]
    return lines


def vertical_slice(project, base_package: str, rel: set[str], prefix: str = "", indent: str = "    ") -> list[str]:
    p = (prefix + "_") if prefix else ""
    features = _children(rel, "features")
    shared = _children(rel, "shared")
    lines = [f'{indent}subgraph {p}features["Features"]']
    lines += [f'{indent}    {_id(p + "feature", name)}["{name}"]' for name in features] or [f'{indent}    {p}feature_none["none yet"]']
    lines += [f"{indent}end", f'{indent}subgraph {p}shared["Shared"]']
    lines += [f'{indent}    {_id(p + "shared", name)}["{name}"]' for name in shared] or [f'{indent}    {p}shared_none["none yet"]']
    lines.append(f"{indent}end")
    for feature in features:
        package = f"{base_package}.features.{feature}"
        used = set()
        for path, text in project.sources.items():
            if project.packages[path] == package or project.packages[path].startswith(package + "."):
                for imported in IMPORT_RE.findall(text):
                    if imported.startswith(f"{base_package}.shared."):
                        used.add(imported[len(base_package) + len(".shared."):].split(".")[0])
        lines += [f"{indent}{_id(p + 'feature', feature)} --> {_id(p + 'shared', name)}" for name in sorted(used & set(shared))]
    return lines


def modular(project, manifest: dict, base_package: str, catalog) -> list[str]:
    modules = {m["name"]: m for m in manifest.get("modules", [])}
    lines = []
    for name, module in modules.items():
        lines.append(f'    {_id("module", name)}["{name}<br/>{module["base"]}"]')
    lines.append('    shared[("shared")]')
    for name in modules:
        package = f"{base_package}.{name}"
        used = set()
        for path, text in project.sources.items():
            if project.packages[path] == package or project.packages[path].startswith(package + "."):
                for imported in IMPORT_RE.findall(text):
                    if imported.startswith(base_package + "."):
                        target = imported[len(base_package) + 1:].split(".")[0]
                        if target != name and (target in modules or target == detect_tools.MODULAR_SHARED):
                            used.add(target)
        for target in sorted(used):
            lines.append(f"    {_id('module', name)} --> {'shared' if target == 'shared' else _id('module', target)}")
    return lines


def diagram(root: Path, manifest: dict, catalog) -> list[str]:
    project = detect_tools.Project(root)
    base_package = manifest["project"]["base-package"]
    rel = detect_tools._relative_packages(project.packages.values(), base_package)
    architecture = manifest["architecture"]
    base = architecture["base"]
    default = catalog.bases.get("hexagonal", {}).get("default_naming", "ports-and-adapters")
    lines = ["flowchart TB" if base == "layered" else "flowchart LR"]
    if base == "hexagonal":
        lines += hexagonal(rel, architecture.get("naming", default))
    elif base == "layered":
        lines += layered(rel)
    elif base == "vertical-slice":
        lines += vertical_slice(project, base_package, rel)
    elif base == "modular-monolith":
        lines += modular(project, manifest, base_package, catalog)
    else:
        raise ValueError(f"no diagram for base {base!r}")
    if base != "modular-monolith":
        stray = detect_tools.stray_packages(rel, base, architecture.get("naming", default))
        if stray:
            lines.append(f'    outside["Outside the base: {", ".join(stray)}"]')
    return lines


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Draw the architecture of a horreo project as Mermaid.")
    parser.add_argument("--root", type=Path, default=Path("."), help="project root (default: .)")
    parser.add_argument("--manifest", type=Path, help="manifest (default: <root>/horreo.toml)")
    parser.add_argument("--catalog", type=Path, help="catalog directory (default: next to this script)")
    args = parser.parse_args(argv)
    manifest_path = args.manifest or args.root / "horreo.toml"
    try:
        manifest = tomllib.loads(manifest_path.read_text(encoding="utf-8"))
        catalog = detect_tools.manifest_tools.load_catalog(args.catalog)
        print("\n".join(diagram(args.root, manifest, catalog)))
    except (OSError, tomllib.TOMLDecodeError, KeyError, ValueError, detect_tools.manifest_tools.ManifestError) as error:
        print(f"error: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
