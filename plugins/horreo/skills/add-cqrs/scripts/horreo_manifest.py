#!/usr/bin/env python3
# synced from shared/scripts/horreo_manifest.py; do not edit
"""Read, validate and update a horreo.toml manifest.

Usage:
    horreo_manifest.py validate      [--manifest PATH] [--catalog DIR] [--json]
    horreo_manifest.py get KEY       [--manifest PATH]
    horreo_manifest.py addons        [--manifest PATH] [--catalog DIR]
    horreo_manifest.py order NAME... [--catalog DIR]
    horreo_manifest.py has-addon NAME [--manifest PATH]
    horreo_manifest.py add-addon NAME [--set KEY=VALUE ...] [--manifest PATH] [--catalog DIR]
    horreo_manifest.py stamp         [--manifest PATH]
    horreo_manifest.py check-catalog [--catalog DIR]

Without --manifest, the manifest is the nearest horreo.toml in the current
directory or above it, up to the root of the git repository; outside a git
repository, only the current directory is searched. When there is
none above and there are some below (a repository with several projects),
the command fails and lists them: run it from a project folder or pass
--manifest.

Exit codes: 0 success, 1 validation failed (or has-addon: absent),
2 usage, input or environment error.

Standard library only. Needs Python 3.11+ for tomllib.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

if sys.version_info < (3, 11):
    sys.exit("horreo_manifest.py needs Python 3.11 or newer (it uses tomllib).")

import tomllib

SCHEMA_VERSION = 1
# The horreo release this script belongs to. tools/tests/test_release.py
# keeps it equal to the plugin version.
HORREO_VERSION = "0.5.0"
MANIFEST_NAME = "horreo.toml"
# Looking for manifests below the current directory: how deep, and which
# folders never hold a project of their own.
SEARCH_DEPTH = 4
SKIPPED_DIRS = {"target", "build", "node_modules"}
STATUSES = ("stable", "experimental", "planned")
OPTION_TYPES = {"boolean": bool, "integer": int, "string": str}

NAME_RE = re.compile(r"^[a-z][a-z0-9]*(-[a-z0-9]+)*$")
PACKAGE_RE = re.compile(r"^[a-z_][a-z0-9_]*(\.[a-z_][a-z0-9_]*)*$")
MODULE_RE = re.compile(r"^[a-z][a-z0-9]*$")
# The words Java 25 keeps for itself (JLS 3.9, with `true`, `false` and `null`): javac refuses each one as a segment of
# a package. The contextual ones without a hyphen (`record`, `var`, `module`...) are not here: it accepts them.
JAVA_RESERVED_WORDS = frozenset(
    """
    abstract assert boolean break byte case catch char class const continue default do double else enum extends final
    finally float for goto if implements import instanceof int interface long native new package private protected
    public return short static strictfp super switch synchronized this throw throws transient try void volatile while _
    true false null
    """.split()
)
BARE_KEY_RE = re.compile(r"^[A-Za-z0-9_-]+$")
# The form of a version or an image tag: numbers first, no range, no "x" and no "latest". Whether it exists, or is
# only a line ("4.4-alpine"), cannot be told from the text.
VERSION_RE = re.compile(r"^[0-9]+(\.[0-9]+)+([._+-](?!(?:x|latest)(?![A-Za-z0-9]))[A-Za-z0-9]+)*$")
RELEASE_RE = re.compile(r"^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$")
SCHEMA_LINE_RE = re.compile(r"^schema\s*=.*$", re.MULTILINE)

PLACEHOLDER_RE = re.compile(r"\{([^{}]*)\}")
EVENT_TYPE_PLACEHOLDERS = ("base-package", "service", "event-name", "aggregate", "change", "major")
# What is left of an event type format without its placeholders. RabbitMQ
# routes by the type, so it holds no spaces and no wildcards.
EVENT_TYPE_TEXT_RE = re.compile(r"[A-Za-z0-9._:/-]*")

TOP_LEVEL_KEYS = ("schema", "horreo-version", "project", "stack", "versions", "architecture", "modules", "addons")
PROJECT_KEYS = ("name", "group", "base-package")
ARCHITECTURE_KEYS = ("base", "naming")
MODULE_KEYS = ("name", "base", "naming")


class ManifestError(Exception):
    """Input that cannot be read at all (missing file, invalid TOML...)."""


@dataclass
class Catalog:
    languages: dict = field(default_factory=dict)
    bases: dict = field(default_factory=dict)
    addons: dict = field(default_factory=dict)
    presets: dict = field(default_factory=dict)


# --------------------------------------------------------------------------
# Loading
# --------------------------------------------------------------------------


def read_toml(path: Path) -> dict:
    try:
        with path.open("rb") as handle:
            return tomllib.load(handle)
    except FileNotFoundError:
        raise ManifestError(f"{path}: file not found") from None
    except tomllib.TOMLDecodeError as error:
        raise ManifestError(f"{path}: invalid TOML: {error}") from None


def _display(path: Path) -> str:
    try:
        return os.path.relpath(path)
    except ValueError:
        return str(path)


def manifests_below(start: Path, depth: int = SEARCH_DEPTH) -> list[Path]:
    """The manifests in the folders under start, at most `depth` levels down."""
    found: list[Path] = []
    level = [start]
    for _ in range(depth):
        following = []
        for directory in level:
            try:
                children = sorted(child for child in directory.iterdir() if child.is_dir())
            except OSError:
                continue
            for child in children:
                if child.name.startswith(".") or child.name in SKIPPED_DIRS:
                    continue
                if (child / MANIFEST_NAME).is_file():
                    found.append(child / MANIFEST_NAME)
                following.append(child)
        level = following
    return sorted(found)


def find_manifest(start: Path | None = None) -> Path:
    """The nearest horreo.toml in start or above, up to the git repository root.

    Outside a git repository only start itself is searched: with no
    repository root to stop at, the search would climb to the filesystem
    root and could pick up an unrelated manifest.

    Raises ManifestError when there is none, listing the manifests found
    below start so the caller can choose one.
    """
    start = (start or Path.cwd()).resolve()
    candidates = (start, *start.parents)
    git_root = next((directory for directory in candidates if (directory / ".git").exists()), None)
    if git_root is None:
        candidates = (start,)
    for directory in candidates:
        if (directory / MANIFEST_NAME).is_file():
            return directory / MANIFEST_NAME
        if directory == git_root:
            break
    below = manifests_below(start)
    if not below:
        raise ManifestError(f"{MANIFEST_NAME}: file not found in {_display(start)} or above")
    listing = "\n".join(f"  {_display(path)}" for path in below)
    raise ManifestError(
        f"no {MANIFEST_NAME} in {_display(start)} or above; {len(below)} below it:\n{listing}\n"
        "Run the command from that project's folder, or pass --manifest <path> (--root <folder> for horreo_detect.py)."
    )


def default_catalog_dir() -> Path:
    """Find the catalog next to this script.

    Inside a skill the catalog is synced to assets/catalog/; in the horreo
    repository it lives in catalog/ at the root.
    """
    here = Path(__file__).resolve().parent
    candidates = (here.parent / "assets" / "catalog", here.parent.parent / "catalog")
    for candidate in candidates:
        if (candidate / "bases.toml").is_file():
            return candidate
    raise ManifestError(
        "catalog not found; looked in "
        + ", ".join(str(candidate) for candidate in candidates)
        + ". Pass --catalog DIR."
    )


def load_catalog(directory: Path | None = None) -> Catalog:
    directory = directory or default_catalog_dir()
    bases_file = read_toml(directory / "bases.toml")
    addons_file = read_toml(directory / "addons.toml")
    presets_path = directory / "presets.toml"
    presets_file = read_toml(presets_path) if presets_path.is_file() else {}
    return Catalog(
        languages=bases_file.get("languages", {}),
        bases=bases_file.get("bases", {}),
        addons=addons_file.get("addons", {}),
        presets=presets_file.get("presets", {}),
    )


# --------------------------------------------------------------------------
# Catalog consistency
# --------------------------------------------------------------------------


def _unknown(values, known) -> list:
    return [value for value in values if value not in known]


def _event_type_problem(value: str) -> str | None:
    """Why `value` cannot be the format of the event types, None when it can."""
    used = PLACEHOLDER_RE.findall(value)
    unknown = _unknown(used, EVENT_TYPE_PLACEHOLDERS)
    if unknown:
        return f"unknown placeholder {{{unknown[0]}}} (known: {', '.join(EVENT_TYPE_PLACEHOLDERS)})"
    if not EVENT_TYPE_TEXT_RE.fullmatch(PLACEHOLDER_RE.sub("", value)):
        return "only letters, digits and . _ : / - may surround the placeholders"
    if "major" not in used:
        return "needs {major}: a breaking change publishes a new type"
    if "event-name" not in used and not {"aggregate", "change"} <= set(used):
        return "needs {event-name}, or both {aggregate} and {change}, to tell the events apart"
    return None


OPTION_FORMATS = {"event-type": _event_type_problem}


def _option_errors(where: str, option: dict) -> list[str]:
    has_values = "values" in option
    has_type = "type" in option
    if has_values == has_type:
        return [f"{where}: needs exactly one of 'values' or 'type'"]
    errors = []
    if has_values:
        values = option["values"]
        if not values or not all(isinstance(value, str) for value in values):
            errors.append(f"{where}: 'values' must be a non-empty list of strings")
        elif "default" in option and option["default"] not in values:
            errors.append(f"{where}: default {option['default']!r} is not one of {values}")
    else:
        if option["type"] not in OPTION_TYPES:
            errors.append(f"{where}: unknown type {option['type']!r}")
        elif "default" in option and not _has_type(option["default"], option["type"]):
            errors.append(f"{where}: default {option['default']!r} is not a {option['type']}")
        if "format" in option:
            if option["type"] != "string" or option["format"] not in OPTION_FORMATS:
                errors.append(f"{where}: unknown format {option['format']!r} for a {option['type']}")
            elif isinstance(option.get("default"), str):
                problem = OPTION_FORMATS[option["format"]](option["default"])
                if problem:
                    errors.append(f"{where}: default {option['default']!r}: {problem}")
    return errors


def _requires_closure(name: str, addons: dict) -> set[str]:
    seen: set[str] = set()
    stack = list(addons.get(name, {}).get("requires", []))
    while stack:
        current = stack.pop()
        if current in seen or current not in addons:
            continue
        seen.add(current)
        stack.extend(addons[current].get("requires", []))
    return seen


def check_catalog(catalog: Catalog) -> list[str]:
    """Return the inconsistencies found in the catalog itself."""
    errors: list[str] = []

    for name, language in catalog.languages.items():
        where = f"languages.{name}"
        if language.get("status") not in STATUSES:
            errors.append(f"{where}: status must be one of {list(STATUSES)}")
        for key in ("frameworks", "builds", "version_key", "versions"):
            if not language.get(key):
                errors.append(f"{where}: missing '{key}'")
        for component, definition in language.get("components", {}).items():
            if not isinstance(definition, dict) or not definition.get("row"):
                errors.append(f"{where}.components.{component}: missing 'row'")

    for name, base in catalog.bases.items():
        where = f"bases.{name}"
        if base.get("status") not in STATUSES:
            errors.append(f"{where}: status must be one of {list(STATUSES)}")
        for language in _unknown(base.get("languages", []), catalog.languages):
            errors.append(f"{where}: unknown language {language!r}")
        if "namings" in base and base.get("default_naming") not in base["namings"]:
            errors.append(f"{where}: default_naming must be one of 'namings'")
        if "default_naming" in base and "namings" not in base:
            errors.append(f"{where}: default_naming without 'namings'")
        for module_base in base.get("module_bases", []):
            if module_base not in catalog.bases:
                errors.append(f"{where}: unknown module base {module_base!r}")
            elif "module_bases" in catalog.bases[module_base]:
                errors.append(f"{where}: module base {module_base!r} cannot itself be modular")

    for name, addon in catalog.addons.items():
        where = f"addons.{name}"
        if addon.get("status") not in STATUSES:
            errors.append(f"{where}: status must be one of {list(STATUSES)}")
        for key in ("requires", "conflicts"):
            for other in addon.get(key, []):
                if other == name:
                    errors.append(f"{where}: lists itself in '{key}'")
                elif other not in catalog.addons:
                    errors.append(f"{where}: unknown add-on {other!r} in '{key}'")
        for base in _unknown(addon.get("supported_bases", []), catalog.bases):
            errors.append(f"{where}: unknown base {base!r}")
        for language in _unknown(addon.get("supported_languages", []), catalog.languages):
            errors.append(f"{where}: unknown language {language!r}")
        if not addon.get("supported_bases"):
            errors.append(f"{where}: 'supported_bases' is empty")
        if not addon.get("supported_languages"):
            errors.append(f"{where}: 'supported_languages' is empty")

        closure = _requires_closure(name, catalog.addons)
        if name in closure:
            errors.append(f"{where}: 'requires' forms a cycle")
        for required in sorted(closure - {name}):
            other = catalog.addons[required]
            for key, label in (("supported_bases", "base"), ("supported_languages", "language")):
                missing = _unknown(addon.get(key, []), other.get(key, []))
                if missing:
                    errors.append(
                        f"{where}: requires {required!r}, which does not support {label} {missing}"
                    )
            if required in addon.get("conflicts", []):
                errors.append(f"{where}: both requires and conflicts with {required!r}")

        for option_name, option in addon.get("options", {}).items():
            errors.extend(_option_errors(f"{where}.options.{option_name}", option))

    for name, preset in catalog.presets.items():
        where = f"presets.{name}"
        base = preset.get("base")
        if base not in catalog.bases:
            errors.append(f"{where}: unknown base {base!r}")
            continue
        chosen = preset.get("addons", [])
        for addon_name in chosen:
            addon = catalog.addons.get(addon_name)
            if addon is None:
                errors.append(f"{where}: unknown add-on {addon_name!r}")
                continue
            if base not in addon.get("supported_bases", []):
                errors.append(f"{where}: add-on {addon_name!r} does not support base {base!r}")
            for required in addon.get("requires", []):
                if required not in chosen:
                    errors.append(f"{where}: add-on {addon_name!r} requires {required!r}")
            for conflict in addon.get("conflicts", []):
                if conflict in chosen:
                    errors.append(f"{where}: add-on {addon_name!r} conflicts with {conflict!r}")

    return errors


# --------------------------------------------------------------------------
# Manifest validation
# --------------------------------------------------------------------------


def _has_type(value, type_name: str) -> bool:
    expected = OPTION_TYPES[type_name]
    if expected is int:
        return isinstance(value, int) and not isinstance(value, bool)
    return isinstance(value, expected)


def _unknown_keys(where: str, table: dict, allowed) -> list[str]:
    return [
        f"{where}: unknown key '{key}' (allowed: {', '.join(allowed)})"
        for key in table
        if key not in allowed
    ]


def _table(data: dict, key: str, errors: list[str]) -> dict | None:
    value = data.get(key)
    if value is None:
        errors.append(f"[{key}]: missing table")
        return None
    if not isinstance(value, dict):
        errors.append(f"[{key}]: must be a table")
        return None
    return value


def _require_string(where: str, table: dict, key: str, pattern, hint: str, errors: list[str]):
    value = table.get(key)
    if value is None:
        errors.append(f"{where}.{key}: missing")
    elif not isinstance(value, str) or not pattern.match(value):
        errors.append(f"{where}.{key}: {value!r} is not valid ({hint})")


def _check_package_words(where: str, value, pattern, errors: list[str]):
    """Report each segment that Java reserves; a value of the wrong form already has its own error."""
    if not isinstance(value, str) or not pattern.match(value):
        return
    for word in dict.fromkeys(value.split(".")):
        if word in JAVA_RESERVED_WORDS:
            errors.append(
                f"{where}: {value!r} is not valid ({word!r} is a reserved word of Java, so the package "
                "would not compile: use another name)"
            )


def _available(kind: str, name: str, entries: dict, where: str, errors: list[str]) -> dict | None:
    """Return the catalog entry, reporting unknown and planned ones."""
    entry = entries.get(name)
    if entry is None:
        errors.append(f"{where}: unknown {kind} {name!r} (known: {', '.join(entries)})")
        return None
    if entry.get("status") == "planned":
        errors.append(f"{where}: {kind} {name!r} is planned and not available yet")
        return None
    return entry


def _check_naming(where: str, table: dict, base_name: str, base: dict, errors: list[str]):
    naming = table.get("naming")
    namings = base.get("namings")
    if naming is None:
        return
    if not namings:
        errors.append(f"{where}.naming: base {base_name!r} has no naming variants")
    elif naming not in namings:
        errors.append(
            f"{where}.naming: {naming!r} is not valid for {base_name!r} "
            f"(allowed: {', '.join(namings)})"
        )


def _check_stack(data: dict, catalog: Catalog, errors: list[str]) -> str | None:
    stack = _table(data, "stack", errors)
    if stack is None:
        return None
    language_name = stack.get("language")
    if language_name is None:
        errors.append("[stack].language: missing")
        return None
    language = _available("language", language_name, catalog.languages, "[stack].language", errors)
    if language is None:
        return None

    version_key = language["version_key"]
    errors.extend(_unknown_keys("[stack]", stack, ("language", version_key, "framework", "build")))
    for key, allowed in (("framework", language["frameworks"]), ("build", language["builds"])):
        value = stack.get(key)
        if value is None:
            errors.append(f"[stack].{key}: missing")
        elif value not in allowed:
            errors.append(f"[stack].{key}: {value!r} is not supported (allowed: {', '.join(allowed)})")
    version = stack.get(version_key)
    if version is None:
        errors.append(f"[stack].{version_key}: missing")
    elif version not in language["versions"]:
        errors.append(
            f"[stack].{version_key}: {version!r} is not supported "
            f"(allowed: {', '.join(str(item) for item in language['versions'])})"
        )
    return language_name


def _check_versions(data: dict, language: str | None, catalog: Catalog, errors: list[str]):
    versions = data.get("versions", {})
    if not isinstance(versions, dict):
        errors.append("[versions]: must be a table")
        return
    if language is None:
        return
    components = catalog.languages[language].get("components", {})
    errors.extend(_unknown_keys("[versions]", versions, components))
    for name, version in versions.items():
        if name not in components:
            continue
        where = f"[versions].{name}"
        if not isinstance(version, str) or not VERSION_RE.fullmatch(version):
            errors.append(f"{where}: {version!r} is not an exact version such as \"1.2.3\" or \"1.2-alpine\"")
            continue
        major = components[name].get("major")
        if major is not None and version.split(".")[0] != str(major):
            errors.append(f"{where}: {version!r} is not supported (the templates are written for {major}.x)")


def _check_architecture(data: dict, language: str | None, catalog: Catalog, errors: list[str]) -> str | None:
    architecture = _table(data, "architecture", errors)
    if architecture is None:
        return None
    errors.extend(_unknown_keys("[architecture]", architecture, ARCHITECTURE_KEYS))
    base_name = architecture.get("base")
    if base_name is None:
        errors.append("[architecture].base: missing")
        return None
    base = _available("base", base_name, catalog.bases, "[architecture].base", errors)
    if base is None:
        return None
    if language is not None and language not in base.get("languages", []):
        errors.append(f"[architecture].base: {base_name!r} does not support language {language!r}")
    _check_naming("[architecture]", architecture, base_name, base, errors)
    _check_modules(data, base_name, base, catalog, errors)
    return base_name


def _check_modules(data: dict, base_name: str, base: dict, catalog: Catalog, errors: list[str]):
    modules = data.get("modules")
    module_bases = base.get("module_bases")
    if not module_bases:
        if modules is not None:
            errors.append(f"[[modules]]: only allowed when the base is modular, not {base_name!r}")
        return
    if not isinstance(modules, list) or not modules:
        errors.append(f"[[modules]]: base {base_name!r} needs at least one module")
        return

    seen: set[str] = set()
    for index, module in enumerate(modules):
        where = f"[[modules]][{index}]"
        if not isinstance(module, dict):
            errors.append(f"{where}: must be a table")
            continue
        errors.extend(_unknown_keys(where, module, MODULE_KEYS))
        _require_string(where, module, "name", MODULE_RE, "lowercase letters and digits", errors)
        name = module.get("name")
        _check_package_words(f"{where}.name", name, MODULE_RE, errors)
        if name in seen:
            errors.append(f"{where}.name: duplicate module {name!r}")
        seen.add(name)

        module_base_name = module.get("base")
        if module_base_name is None:
            errors.append(f"{where}.base: missing")
        elif module_base_name not in module_bases:
            errors.append(
                f"{where}.base: {module_base_name!r} is not valid for a module "
                f"(allowed: {', '.join(module_bases)})"
            )
        else:
            module_base = _available("base", module_base_name, catalog.bases, f"{where}.base", errors)
            if module_base is not None:
                _check_naming(where, module, module_base_name, module_base, errors)


def _check_addons(data: dict, base: str | None, language: str | None, catalog: Catalog, errors: list[str]):
    addons = data.get("addons", {})
    if not isinstance(addons, dict):
        errors.append("[addons]: must be a table")
        return
    for name, options in addons.items():
        where = f"[addons.{name}]"
        if not isinstance(options, dict):
            errors.append(f"{where}: must be a table")
            continue
        addon = _available("add-on", name, catalog.addons, where, errors)
        if addon is None:
            continue
        supported_bases = addon.get("supported_bases", [])
        if base is not None and base not in supported_bases:
            errors.append(
                f"{where}: not supported on base {base!r} (supported: {', '.join(supported_bases)})"
            )
        if language is not None and language not in addon.get("supported_languages", []):
            errors.append(f"{where}: not supported for language {language!r}")
        for required in addon.get("requires", []):
            if required not in addons:
                errors.append(f"{where}: requires add-on {required!r}, which is not in the manifest")
        for conflict in addon.get("conflicts", []):
            if conflict in addons:
                errors.append(f"{where}: conflicts with add-on {conflict!r}")
        _check_addon_options(where, options, addon.get("options", {}), errors)


def _check_addon_options(where: str, given: dict, defined: dict, errors: list[str]):
    for key, value in given.items():
        option = defined.get(key)
        if option is None:
            allowed = ", ".join(defined) or "none"
            errors.append(f"{where}.{key}: unknown option (allowed: {allowed})")
        elif "values" in option:
            if value not in option["values"]:
                errors.append(
                    f"{where}.{key}: {value!r} is not valid (allowed: {', '.join(option['values'])})"
                )
        elif not _has_type(value, option["type"]):
            errors.append(f"{where}.{key}: {value!r} is not a {option['type']}")
        elif "format" in option:
            problem = OPTION_FORMATS[option["format"]](value)
            if problem:
                errors.append(f"{where}.{key}: {value!r}: {problem}")
    for key, option in defined.items():
        if key not in given and "default" not in option:
            errors.append(f"{where}.{key}: missing required option")


def validate_manifest(data: dict, catalog: Catalog) -> list[str]:
    """Return every problem found in a parsed manifest, empty when valid."""
    errors: list[str] = []
    errors.extend(_unknown_keys("manifest", data, TOP_LEVEL_KEYS))

    schema = data.get("schema")
    if schema is None:
        errors.append("schema: missing")
    elif schema != SCHEMA_VERSION:
        errors.append(f"schema: {schema!r} is not supported (expected {SCHEMA_VERSION})")

    version = data.get("horreo-version")
    if version is not None and not (isinstance(version, str) and RELEASE_RE.match(version)):
        errors.append(f"horreo-version: {version!r} is not a release such as \"{HORREO_VERSION}\"")

    project = _table(data, "project", errors)
    if project is not None:
        errors.extend(_unknown_keys("[project]", project, PROJECT_KEYS))
        _require_string("[project]", project, "name", NAME_RE, "lowercase kebab-case", errors)
        _require_string("[project]", project, "group", PACKAGE_RE, "lowercase dotted identifier", errors)
        _require_string(
            "[project]", project, "base-package", PACKAGE_RE, "lowercase dotted package", errors
        )
        _check_package_words("[project].base-package", project.get("base-package"), PACKAGE_RE, errors)

    language = _check_stack(data, catalog, errors)
    _check_versions(data, language, catalog, errors)
    base = _check_architecture(data, language, catalog, errors)
    _check_addons(data, base, language, catalog, errors)
    return errors


# --------------------------------------------------------------------------
# Queries and updates
# --------------------------------------------------------------------------


def ordered_addons(data: dict, catalog: Catalog) -> list[str]:
    """Add-ons of the manifest, each after the add-ons it requires.

    Ties keep the catalog order so the result is deterministic.
    """
    present = [name for name in catalog.addons if name in data.get("addons", {})]
    present += [name for name in data.get("addons", {}) if name not in catalog.addons]
    ordered: list[str] = []

    def visit(name: str, trail: tuple[str, ...]):
        if name in ordered or name in trail:
            return
        for required in catalog.addons.get(name, {}).get("requires", []):
            if required in present:
                visit(required, trail + (name,))
        ordered.append(name)

    for name in present:
        visit(name, ())
    return ordered


def application_order(names: list[str], catalog: Catalog) -> tuple[list[str], list[str]]:
    """Order in which to apply the given add-ons, plus the ones added.

    Add-ons required by the given ones are included, each before the add-ons
    that need it. Returns (ordered names, names added because required).
    """
    unknown = [name for name in names if name not in catalog.addons]
    if unknown:
        raise ManifestError(f"unknown add-on(s): {', '.join(unknown)} (known: {', '.join(catalog.addons)})")
    wanted = set(names)
    for name in names:
        wanted |= _requires_closure(name, catalog.addons)
    ordered = ordered_addons({"addons": dict.fromkeys(wanted, {})}, catalog)
    return ordered, [name for name in ordered if name not in names]


def lookup(data: dict, dotted_key: str):
    current = data
    for part in dotted_key.split("."):
        if not isinstance(current, dict) or part not in current:
            raise KeyError(dotted_key)
        current = current[part]
    return current


def _toml_value(value) -> str:
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, int):
        return str(value)
    return json.dumps(str(value), ensure_ascii=False)


def parse_assignments(assignments: list[str], defined: dict) -> dict:
    """Turn KEY=VALUE strings into typed options using the catalog definition."""
    options: dict = {}
    for assignment in assignments:
        key, separator, raw = assignment.partition("=")
        if not separator or not BARE_KEY_RE.match(key):
            raise ManifestError(f"--set expects KEY=VALUE, got {assignment!r}")
        option_type = defined.get(key, {}).get("type")
        if option_type == "boolean" and raw in ("true", "false"):
            options[key] = raw == "true"
        elif option_type == "integer" and re.fullmatch(r"-?\d+", raw):
            options[key] = int(raw)
        else:
            options[key] = raw
    return options


def stamp_text(original: str, version: str = HORREO_VERSION) -> str:
    """Record `version` as the horreo release the project was created or adopted with.

    The key goes right after `schema`, and only when the manifest has none:
    a recorded release is kept (raising it is the job of an upgrade, not of
    any skill that touches the manifest). Everything else is untouched.
    """
    if "horreo-version" in tomllib.loads(original):
        return original
    line = f'horreo-version = "{version}"'
    schema = SCHEMA_LINE_RE.search(original)
    if schema:
        return original[: schema.end()] + "\n" + line + original[schema.end() :]
    return line + "\n" + original


def stamp(manifest_path: Path) -> str:
    """Stamp the manifest file if needed and return the release it records."""
    original = manifest_path.read_text(encoding="utf-8")
    try:
        updated = stamp_text(original)
        recorded = tomllib.loads(updated)["horreo-version"]
    except (tomllib.TOMLDecodeError, KeyError) as error:
        raise ManifestError(f"{manifest_path}: cannot stamp automatically ({error}); edit it by hand") from error
    if updated != original:
        manifest_path.write_text(updated, encoding="utf-8")
    return recorded


def add_addon(manifest_path: Path, name: str, options: dict, catalog: Catalog) -> list[str]:
    """Append an [addons.<name>] table to the manifest.

    The text is appended so existing content and comments are untouched.
    Nothing is written unless the resulting manifest is valid.
    """
    original = manifest_path.read_text(encoding="utf-8")
    current = tomllib.loads(original)
    if name in current.get("addons", {}):
        return [f"[addons.{name}]: already in the manifest"]

    lines = [f"[addons.{name}]"]
    lines += [f"{key} = {_toml_value(value)}" for key, value in options.items()]
    separator = "" if original.endswith("\n\n") else "\n" if original.endswith("\n") else "\n\n"
    updated = original + separator + "\n".join(lines) + "\n"

    try:
        errors = validate_manifest(tomllib.loads(updated), catalog)
    except tomllib.TOMLDecodeError as error:
        return [f"cannot append the table automatically ({error}); edit {manifest_path.name} by hand"]
    if not errors:
        manifest_path.write_text(updated, encoding="utf-8")
    return errors


# --------------------------------------------------------------------------
# Command line
# --------------------------------------------------------------------------


def _report(errors: list[str], subject: str, as_json: bool = False) -> int:
    if as_json:
        print(json.dumps({"valid": not errors, "errors": errors}, indent=2))
    elif errors:
        print(f"{subject}: {len(errors)} problem(s)", file=sys.stderr)
        for error in errors:
            print(f"  - {error}", file=sys.stderr)
    else:
        print(f"{subject}: OK")
    return 1 if errors else 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Read, validate and update a horreo.toml manifest.")
    commands = parser.add_subparsers(dest="command", required=True)

    def command(name: str, help_text: str, manifest: bool = True, catalog: bool = True):
        sub = commands.add_parser(name, help=help_text)
        if manifest:
            sub.add_argument(
                "--manifest",
                type=Path,
                help="default: the nearest horreo.toml here or above, within the git repository"
                " (outside one, ./horreo.toml)",
            )
        if catalog:
            sub.add_argument("--catalog", type=Path, help="catalog directory (default: bundled)")
        return sub

    validate = command("validate", "check the manifest against the catalog")
    validate.add_argument("--json", action="store_true", help="print the result as JSON")
    get = command("get", "print one value, for example architecture.base", catalog=False)
    get.add_argument("key")
    command("addons", "list the applied add-ons in dependency order")
    order = command("order", "print the order in which to apply add-ons, adding required ones", manifest=False)
    order.add_argument("names", nargs="+", metavar="NAME")
    has_addon = command("has-addon", "exit 0 if the add-on is in the manifest, 1 otherwise", catalog=False)
    has_addon.add_argument("name")
    add = command("add-addon", "append an add-on table after validating the result")
    add.add_argument("name")
    add.add_argument("--set", action="append", default=[], metavar="KEY=VALUE", dest="assignments")
    command("stamp", "record the horreo release the project was created or adopted with, if missing", catalog=False)
    command("check-catalog", "check the catalog for inconsistencies", manifest=False)
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    try:
        if getattr(args, "manifest", False) is None:
            args.manifest = find_manifest()
            if args.manifest.parent != Path.cwd().resolve():
                print(f"using {_display(args.manifest)}", file=sys.stderr)
        if args.command == "check-catalog":
            return _report(check_catalog(load_catalog(args.catalog)), "catalog")

        if args.command == "order":
            ordered, added = application_order(args.names, load_catalog(args.catalog))
            for name in ordered:
                print(name)
            if added:
                print(f"added because required: {', '.join(added)}", file=sys.stderr)
            return 0

        if args.command == "get":
            try:
                value = lookup(read_toml(args.manifest), args.key)
            except KeyError:
                print(f"{args.manifest}: no value at '{args.key}'", file=sys.stderr)
                return 1
            print(value if isinstance(value, str) else json.dumps(value))
            return 0

        if args.command == "stamp":
            read_toml(args.manifest)
            print(f"{args.manifest}: horreo-version = {stamp(args.manifest)}")
            return 0

        if args.command == "has-addon":
            return 0 if args.name in read_toml(args.manifest).get("addons", {}) else 1

        catalog = load_catalog(args.catalog)
        if args.command == "validate":
            return _report(validate_manifest(read_toml(args.manifest), catalog), str(args.manifest), args.json)

        if args.command == "addons":
            for name in ordered_addons(read_toml(args.manifest), catalog):
                print(name)
            return 0

        if args.command == "add-addon":
            read_toml(args.manifest)
            defined = catalog.addons.get(args.name, {}).get("options", {})
            options = parse_assignments(args.assignments, defined)
            errors = add_addon(args.manifest, args.name, options, catalog)
            if errors:
                return _report(errors, f"{args.manifest} (not modified)")
            print(f"{args.manifest}: added [addons.{args.name}]")
            return 0
    except ManifestError as error:
        print(f"error: {error}", file=sys.stderr)
        return 2
    return 2


if __name__ == "__main__":
    sys.exit(main())
