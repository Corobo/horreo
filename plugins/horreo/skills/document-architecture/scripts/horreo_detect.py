#!/usr/bin/env python3
# synced from shared/scripts/horreo_detect.py; do not edit
"""Describe an existing project in the terms of a horreo manifest.

Usage:
    horreo_detect.py detect  [--root DIR] [--catalog DIR]
    horreo_detect.py propose [--root DIR] [--catalog DIR] [--base BASE [--naming NAMING]]
                             [--module NAME=BASE[:NAMING] ...]
    horreo_detect.py drift   [--root DIR] [--manifest PATH] [--catalog DIR]

`detect` prints a JSON report: the project, the stack, the base (and the
modules of a modular monolith) the packages match, the add-ons whose
pieces are present, the evidence for each, the capabilities that are
present but not in the shape horreo's add-on gives them ("partial"), and
the blockers that prevent a manifest.

`propose` prints the horreo.toml the report implies. It exits 1, writing
the reasons to standard error, when the project cannot be described: a
blocker, or a base that the packages do not match. `--base`, `--naming`
and `--module` supply the user's answer for a base or a module base the
packages do not settle.

`drift` compares the manifest with the report and prints one line per
difference: base, naming, modules, add-ons recorded without their pieces,
add-ons present but not recorded, and packages outside the places the
base the manifest records defines. It exits 0 when there is no drift
and 1 otherwise.

Without --root, the project is the folder of the nearest horreo.toml in
the current directory or above it (within the git repository; outside
one, only the current directory); with none
above, it is the current directory, unless there are manifests below it,
in which case the command fails and lists them.

A pom.xml whose parent is not spring-boot-starter-parent is read through
its chain of local parents (`relativePath`, `../pom.xml` by default): the
Spring Boot version, the properties, the dependencies and the build
plugins they declare count as the project's. A parent that is not on disk,
is not valid XML or closes a cycle of parents is a blocker; nothing is
downloaded.

Detection reads files only and never runs the build. It knows Java
projects built with Maven on Spring Boot, the only stack in the catalog.
An add-on is reported only when the pieces horreo's own add-on leaves
behind are there; anything else is reported as partial, never guessed.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import tomllib
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import horreo_manifest as manifest_tools  # noqa: E402

POM_NS = {"m": "http://maven.apache.org/POM/4.0.0"}
PACKAGE_RE = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.MULTILINE)
SUPPORTED_BOOT_MAJOR = 4
BOOT_PARENT = "spring-boot-starter-parent"

# Package roles of the hexagonal base, relative to the base package, for each
# naming variant. Kept in step with shared/references/java/layouts.md.
HEXAGONAL_NAMINGS = {
    "ports-and-adapters": {
        "domain": "domain",
        "port_in": "application.port.in",
        "port_out": "application.port.out",
        "use_cases": "application.usecase",
        "adapter_in": "infrastructure.adapter.in",
        "adapter_out": "infrastructure.adapter.out",
        "roots": ("domain", "application", "infrastructure"),
    },
    "clean": {
        "domain": "entity",
        "port_in": "usecase.boundary.in",
        "port_out": "usecase.boundary.out",
        "use_cases": "usecase.interactor",
        "adapter_in": "adapter.in",
        "adapter_out": "adapter.out",
        "roots": ("entity", "usecase", "adapter", "framework"),
    },
    "onion": {
        "domain": "core.domain",
        "port_in": "core.application.api",
        "port_out": "core.application.spi",
        "use_cases": "core.application.service",
        "adapter_in": "infrastructure.in",
        "adapter_out": "infrastructure.out",
        "roots": ("core", "infrastructure"),
    },
}
LAYERED_ROOTS = (
    "controller", "service", "repository", "client", "model", "dto", "config", "exception", "messaging",
    "scheduling",
)
VERTICAL_SLICE_ROOTS = ("features", "shared")
MODULAR_SHARED = "shared"


# --------------------------------------------------------------------------
# Reading the project
# --------------------------------------------------------------------------


class Project:
    """The facts detection works from: build file, packages and sources."""

    def __init__(self, root: Path):
        self.root = root
        self.pom = root / "pom.xml"
        self.dependencies: set[str] = set()
        self.plugins: set[str] = set()
        self.properties: dict[str, str] = {}
        self.parent: tuple[str, str] | None = None
        self.parents: list[Path] = []
        self.parent_problem: str | None = None
        self.group = self.artifact = None
        self.sources: dict[Path, str] = {}
        self.packages: dict[Path, str] = {}
        if self.pom.is_file():
            self._read_pom()
        main = root / "src" / "main" / "java"
        if main.is_dir():
            for path in sorted(main.rglob("*.java")):
                text = path.read_text(encoding="utf-8", errors="replace")
                self.sources[path] = text
                match = PACKAGE_RE.search(text)
                self.packages[path] = match.group(1) if match else ""

    def _read_pom(self):
        tree = ET.parse(self.pom).getroot()

        def text(element, path):
            found = element.find(path, POM_NS)
            return found.text.strip() if found is not None and found.text else None

        parent = tree.find("m:parent", POM_NS)
        if parent is not None:
            self.parent = (text(parent, "m:artifactId"), text(parent, "m:version"))
        self.group = text(tree, "m:groupId") or (text(parent, "m:groupId") if parent is not None else None)
        self.artifact = text(tree, "m:artifactId")
        properties = tree.find("m:properties", POM_NS)
        if properties is not None:
            for child in properties:
                self.properties[child.tag.split("}")[-1]] = (child.text or "").strip()
        for dependency in tree.iter(f"{{{POM_NS['m']}}}dependency"):
            artifact = text(dependency, "m:artifactId")
            if artifact:
                self.dependencies.add(artifact)
        for plugin in tree.iter(f"{{{POM_NS['m']}}}plugin"):
            artifact = text(plugin, "m:artifactId")
            if artifact:
                self.plugins.add(artifact)
        if parent is not None and self.parent[0] != BOOT_PARENT:
            self._read_local_parents(self.pom, parent, text)

    def _read_local_parents(self, pom: Path, parent, text):
        """Follow the chain of local parents up to spring-boot-starter-parent.

        Only what a child inherits is taken: properties (the child's win),
        the dependencies of <dependencies> and the plugins of <build><plugins>.
        Managed versions (dependencyManagement, pluginManagement) are not
        dependencies of the project and are left out.
        """
        seen: set[Path] = {self.pom.resolve()}
        while parent is not None:
            declared = (text(parent, "m:groupId"), text(parent, "m:artifactId"))
            relative = parent.find("m:relativePath", POM_NS)
            if relative is not None and not (relative.text or "").strip():
                self.parent_problem = (
                    f"parent {declared[0]}:{declared[1]} has an empty relativePath, so it is not read from disk;"
                    " detection does not download it"
                )
                return
            candidate = (pom.parent / ((relative.text or "").strip() if relative is not None else "../pom.xml"))
            if candidate.is_dir():
                candidate = candidate / "pom.xml"
            candidate = candidate.resolve()
            if candidate in seen:
                self.parent_problem = (
                    f"parent {declared[0]}:{declared[1]} at {candidate} is already in the chain of parents"
                    " (a cycle); detection stops there"
                )
                return
            if not candidate.is_file():
                self.parent_problem = (
                    f"parent {declared[0]}:{declared[1]} is not on disk at {candidate};"
                    " detection does not download it"
                )
                return
            seen.add(candidate)
            try:
                tree = ET.parse(candidate).getroot()
            except ET.ParseError as error:
                self.parent_problem = (
                    f"parent {declared[0]}:{declared[1]} at {candidate} is not valid XML ({error});"
                    " fix it and run detection again"
                )
                return
            grand = tree.find("m:parent", POM_NS)
            found = (
                text(tree, "m:groupId") or (text(grand, "m:groupId") if grand is not None else None),
                text(tree, "m:artifactId"),
            )
            if found != declared:
                self.parent_problem = (
                    f"parent {declared[0]}:{declared[1]} is not the pom.xml at {candidate}"
                    f" ({found[0]}:{found[1]}); detection does not download it"
                )
                return
            self.parents.append(candidate)
            properties = tree.find("m:properties", POM_NS)
            if properties is not None:
                for child in properties:
                    self.properties.setdefault(child.tag.split("}")[-1], (child.text or "").strip())
            for dependency in tree.findall("m:dependencies/m:dependency", POM_NS):
                artifact = text(dependency, "m:artifactId")
                if artifact:
                    self.dependencies.add(artifact)
            for plugin in tree.findall("m:build/m:plugins/m:plugin", POM_NS):
                artifact = text(plugin, "m:artifactId")
                if artifact:
                    self.plugins.add(artifact)
            if grand is None:
                self.parent = None
                return
            self.parent = (text(grand, "m:artifactId"), text(grand, "m:version"))
            if self.parent[0] == BOOT_PARENT:
                return
            pom, parent = candidate, grand

    def classes(self) -> dict[str, list[str]]:
        """Simple class name -> packages that declare a file with that name."""
        found: dict[str, list[str]] = {}
        for path, package in self.packages.items():
            if path.stem != "package-info":
                found.setdefault(path.stem, []).append(package)
        return found

    def sources_with(self, needle: str) -> list[Path]:
        return [path for path, text in self.sources.items() if needle in text]

    def relative(self, path: Path) -> str:
        return path.relative_to(self.root).as_posix()


def _java_version(properties: dict[str, str]) -> int | None:
    for key in ("java.version", "maven.compiler.release", "maven.compiler.source"):
        raw = properties.get(key)
        if raw:
            raw = raw.removeprefix("1.") if raw.startswith("1.") else raw
            if raw.isdigit():
                return int(raw)
    return None


def _under(packages, prefix: str) -> list[str]:
    """Packages equal to or inside prefix (relative names)."""
    return [p for p in packages if p == prefix or p.startswith(prefix + ".")]


def _relative_packages(packages, base: str) -> set[str]:
    rel = set()
    for package in packages:
        if package == base:
            continue
        if package.startswith(base + "."):
            rel.add(package[len(base) + 1:])
    return rel


# --------------------------------------------------------------------------
# Bases
# --------------------------------------------------------------------------


def detect_base(rel: set[str]) -> list[tuple[str, str | None]]:
    """Every (base, naming) the relative packages match."""
    candidates: list[tuple[str, str | None]] = []
    for naming, roles in HEXAGONAL_NAMINGS.items():
        if _under(rel, roles["domain"]) and _under(rel, roles["port_in"]):
            candidates.append(("hexagonal", naming))
    if _under(rel, "features"):
        candidates.append(("vertical-slice", None))
    if _under(rel, "service") and (_under(rel, "repository") or _under(rel, "model") or _under(rel, "controller")):
        candidates.append(("layered", None))
    return candidates


def stray_packages(rel: set[str], base: str, naming: str | None) -> list[str]:
    """Top-level packages that the base does not define."""
    if base == "hexagonal":
        allowed = HEXAGONAL_NAMINGS.get(naming or "ports-and-adapters", {}).get("roots", ())
    elif base == "layered":
        allowed = LAYERED_ROOTS
    elif base == "vertical-slice":
        allowed = VERTICAL_SLICE_ROOTS
    else:
        return []
    return sorted({p.split(".")[0] for p in rel} - set(allowed))


class Context:
    """One place a base applies: the project, or one module of it."""

    def __init__(self, name: str | None, package: str, rel: set[str], base: str | None, naming: str | None):
        self.name, self.package, self.rel, self.base, self.naming = name, package, rel, base, naming

    def where(self) -> str:
        return f"module {self.name}" if self.name else "project"


# --------------------------------------------------------------------------
# Add-ons
# --------------------------------------------------------------------------


def _in_contexts(contexts: list[Context], check) -> list[str]:
    return [context.where() for context in contexts if context.base and check(context)]


def _class_endswith(project: Project, context: Context, suffix: str, inside: str = "") -> bool:
    prefix = context.package + (("." + inside) if inside else "")
    for name, packages in project.classes().items():
        if name.endswith(suffix) and any(p == prefix or p.startswith(prefix + ".") for p in packages):
            return True
    return False


def _cqrs(project: Project, context: Context) -> bool:
    if context.base == "hexagonal":
        port_in = HEXAGONAL_NAMINGS[context.naming]["port_in"]
        return bool(_under(context.rel, port_in + ".command") and _under(context.rel, port_in + ".query"))
    if context.base == "layered":
        return bool(_under(context.rel, "service.command") and _under(context.rel, "service.query"))
    if context.base == "vertical-slice":
        return _class_endswith(project, context, "CommandHandler", "features") or _class_endswith(
            project, context, "QueryHandler", "features"
        )
    return False


def _projections(project: Project, context: Context) -> bool:
    if context.base == "hexagonal":
        return bool(_under(context.rel, HEXAGONAL_NAMINGS[context.naming]["port_in"] + ".projection"))
    if context.base == "layered":
        return bool(_under(context.rel, "service.projection"))
    if context.base == "vertical-slice":
        return _class_endswith(project, context, "Projector", "features")
    return False


def _saga(project: Project, context: Context) -> bool:
    if context.base == "hexagonal":
        return _class_endswith(project, context, "Saga", HEXAGONAL_NAMINGS[context.naming]["domain"])
    return False


def detect_addons(project: Project, contexts: list[Context]) -> tuple[dict, dict, dict, list[str]]:
    """Return (add-ons with options, evidence, partial, uncertain)."""
    addons: dict[str, dict] = {}
    evidence: dict[str, list[str]] = {}
    partial: dict[str, str] = {}
    uncertain: list[str] = []
    deps, plugins, classes = project.dependencies, project.plugins, project.classes()
    resources = project.root / "src" / "main" / "resources"

    # cqrs
    where = _in_contexts(contexts, lambda c: _cqrs(project, c))
    if where:
        addons["cqrs"] = {}
        evidence["cqrs"] = [f"separate command and query packages or handlers in the {w}" for w in where]

    # persistence
    migrations = resources / "db" / "migration"
    flyway = "spring-boot-starter-flyway" in deps or "flyway-core" in deps
    if flyway and "postgresql" in deps and migrations.is_dir():
        addons["persistence"] = {"database": "postgresql", "migrations": "flyway"}
        evidence["persistence"] = ["Flyway and the PostgreSQL driver in pom.xml", "src/main/resources/db/migration"]
    else:
        data = sorted(deps & {"spring-boot-starter-data-jpa", "spring-boot-starter-jdbc", "spring-boot-starter-data-jdbc"})
        if data or flyway:
            missing = [
                label
                for label, present in (
                    ("Flyway", flyway),
                    ("the PostgreSQL driver", "postgresql" in deps),
                    ("src/main/resources/db/migration", migrations.is_dir()),
                )
                if not present
            ]
            partial["persistence"] = f"data access ({', '.join(data) or 'Flyway'}) without {', '.join(missing)}"

    # rest-api
    contracts = [resources / "openapi.yaml"] + sorted((resources / "openapi").glob("*.yaml"))
    contracts = [path for path in contracts if path.is_file()]
    if "openapi-generator-maven-plugin" in plugins and contracts:
        addons["rest-api"] = {"style": "contract-first"}
        evidence["rest-api"] = ["openapi-generator-maven-plugin in pom.xml"] + [project.relative(p) for p in contracts]
    elif project.sources_with("@RestController") or project.sources_with("@Controller"):
        partial["rest-api"] = "HTTP controllers without an OpenAPI contract and its generated interfaces"

    # messaging-publisher
    senders = [name for name in ("KafkaMessageSender", "RabbitMessageSender") if name in classes]
    has_outbox = "Outbox" in classes and "OutboxRelay" in classes
    if len(senders) == 1:
        broker = "kafka" if senders[0].startswith("Kafka") else "rabbitmq"
        addons["messaging-publisher"] = {"broker": broker, "outbox": has_outbox}
        evidence["messaging-publisher"] = [f"class {senders[0]}"] + (["classes Outbox and OutboxRelay"] if has_outbox else [])
    elif len(senders) > 1:
        uncertain.append("messaging-publisher: both a Kafka and a RabbitMQ sender; ask which broker the manifest records")
    elif [
        path
        for path in project.sources_with("KafkaTemplate") + project.sources_with("RabbitTemplate")
        # A dead-letter recoverer of the consumer sends with the template too; that is not publishing.
        if "DeadLetterPublishingRecoverer" not in project.sources[path]
    ]:
        partial["messaging-publisher"] = "messages are sent without a MessageSender port and an outbox"

    # messaging-consumer
    kafka_listeners = project.sources_with("@KafkaListener")
    rabbit_listeners = project.sources_with("@RabbitListener")
    if "Inbox" in classes and (kafka_listeners or rabbit_listeners):
        if kafka_listeners and rabbit_listeners:
            uncertain.append("messaging-consumer: both Kafka and RabbitMQ listeners; ask which broker the manifest records")
        else:
            broker = "kafka" if kafka_listeners else "rabbitmq"
            addons["messaging-consumer"] = {"broker": broker, "idempotency": "inbox"}
            evidence["messaging-consumer"] = ["class Inbox"] + [
                f"listener {project.relative(p)}" for p in (kafka_listeners or rabbit_listeners)
            ]
    elif kafka_listeners or rabbit_listeners:
        partial["messaging-consumer"] = "message listeners without an inbox"

    # projections
    where = _in_contexts(contexts, lambda c: _projections(project, c))
    if where:
        addons["projections"] = {}
        evidence["projections"] = [f"a projection package or projector in the {w}" for w in where]

    # scheduled-jobs
    scheduled = [p for p in project.sources_with("@Scheduled") if p.stem != "OutboxRelay"]
    if "shedlock-spring" in deps and (scheduled or "messaging-publisher" not in addons):
        addons["scheduled-jobs"] = {"lock": "shedlock"}
        evidence["scheduled-jobs"] = ["shedlock-spring in pom.xml"] + [f"job {project.relative(p)}" for p in scheduled]
    elif "shedlock-spring" in deps:
        uncertain.append("scheduled-jobs: ShedLock is there for the outbox relay and no job exists; ask whether jobs were set up")
    elif scheduled:
        partial["scheduled-jobs"] = "@Scheduled methods without a distributed lock"

    # auth
    if "spring-boot-starter-security-oauth2-resource-server" in deps:
        addons["auth"] = {"provider": "keycloak"}
        evidence["auth"] = ["spring-boot-starter-security-oauth2-resource-server in pom.xml"]
        if not list((project.root / "src" / "test" / "resources" / "keycloak").glob("*-realm.json")):
            uncertain.append("auth: no Keycloak realm under src/test/resources/keycloak; the provider is assumed")
    elif deps & {"spring-boot-starter-security", "spring-boot-starter-oauth2-resource-server"}:
        partial["auth"] = "Spring Security without the JWT resource server starter"

    # observability
    if "spring-boot-starter-opentelemetry" in deps:
        addons["observability"] = {}
        evidence["observability"] = ["spring-boot-starter-opentelemetry in pom.xml"]
    elif "spring-boot-starter-actuator" in deps:
        partial["observability"] = "Actuator without OpenTelemetry traces and metrics"

    # event-sourcing
    if "EventStore" in classes and "StoredEvent" in classes:
        if any(context.base == "hexagonal" for context in contexts):
            addons["event-sourcing"] = {}
            evidence["event-sourcing"] = ["classes EventStore and StoredEvent"]
        else:
            partial["event-sourcing"] = "an EventStore outside a hexagonal base, which the add-on does not support"
    elif "axon-spring-boot-starter" in deps:
        partial["event-sourcing"] = "event sourcing with Axon Framework instead of an EventStore over the database"

    # saga
    where = _in_contexts(contexts, lambda c: _saga(project, c))
    if where:
        addons["saga"] = {}
        evidence["saga"] = [f"a …Saga class in the domain of the {w}" for w in where]

    return addons, evidence, partial, uncertain


# --------------------------------------------------------------------------
# Report
# --------------------------------------------------------------------------


def detect(root: Path, catalog) -> dict:
    project = Project(root)
    report: dict = {
        "project": {},
        "stack": {},
        "spring-boot": None,
        "architecture": {},
        "modules": [],
        "addons": {},
        "evidence": {},
        "partial": {},
        "uncertain": [],
        "blockers": [],
        "stray": {},
        "packages": [],
        "module-packages": {},
        "architecture-tests": [],
    }
    if not project.pom.is_file():
        report["blockers"].append("no pom.xml: only Java projects built with Maven can be detected")
        return report
    if project.parent_problem:
        report["blockers"].append(project.parent_problem)
    elif project.parent is None or project.parent[0] != BOOT_PARENT:
        report["blockers"].append("pom.xml does not inherit from spring-boot-starter-parent")
    else:
        report["spring-boot"] = project.parent[1]
        major = (project.parent[1] or "0").split(".")[0]
        if not major.isdigit() or int(major) < SUPPORTED_BOOT_MAJOR:
            report["blockers"].append(
                f"Spring Boot {project.parent[1]}: horreo needs {SUPPORTED_BOOT_MAJOR}.x; upgrade it first"
                " (upgrade-java-spring-boot)"
            )
    java = _java_version(project.properties)
    versions = catalog.languages.get("java", {}).get("versions", [])
    if java not in versions:
        report["blockers"].append(
            f"Java {java if java is not None else 'version not declared'}: horreo needs one of {versions};"
            " upgrade it first (upgrade-java-spring-boot)"
        )
    report["stack"] = {"language": "java", "java": java, "framework": "spring-boot", "build": "maven"}

    applications = [p for p, text in project.sources.items() if "@SpringBootApplication" in text]
    if len(applications) != 1:
        report["blockers"].append(
            f"{len(applications)} classes annotated with @SpringBootApplication; expected exactly one"
        )
        return report
    base_package = project.packages[applications[0]]
    report["project"] = {"name": project.artifact, "group": project.group, "base-package": base_package}
    outside = sorted({p for p in project.packages.values() if p != base_package and not p.startswith(base_package + ".")})
    if outside:
        report["uncertain"].append(f"packages outside the base package {base_package}: {', '.join(outside)}")

    rel = _relative_packages(project.packages.values(), base_package)
    report["packages"] = sorted(rel)
    contexts: list[Context] = []
    if any(dep.startswith("spring-modulith") for dep in project.dependencies):
        report["architecture"] = {"base": "modular-monolith"}
        for name in sorted({p.split(".")[0] for p in rel} - {MODULAR_SHARED}):
            module_rel = _relative_packages(_under(rel, name), name)
            report["module-packages"][name] = sorted(module_rel)
            candidates = detect_base(module_rel)
            entry: dict = {"name": name, "base": None}
            if len(candidates) == 1:
                entry["base"], naming = candidates[0]
                if naming:
                    entry["naming"] = naming
                stray = stray_packages(module_rel, entry["base"], naming)
                if stray:
                    report["stray"][f"module {name}"] = stray
            else:
                report["uncertain"].append(
                    f"module {name}: its packages match "
                    + (" and ".join(b for b, _ in candidates) if candidates else "no base")
                )
            report["modules"].append(entry)
            module_naming = naming if len(candidates) == 1 else None
            contexts.append(Context(name, f"{base_package}.{name}", module_rel, entry["base"], module_naming))
    else:
        candidates = detect_base(rel)
        if len(candidates) == 1:
            base, naming = candidates[0]
            report["architecture"] = {"base": base} | ({"naming": naming} if naming else {})
            contexts.append(Context(None, base_package, rel, base, naming))
            stray = stray_packages(rel, base, naming)
            if stray:
                report["stray"]["project"] = stray
        else:
            report["uncertain"].append(
                "the packages match "
                + (" and ".join(f"{b} ({n})" if n else b for b, n in candidates) if candidates else "no base")
                + f"; top-level packages: {', '.join(sorted({p.split('.')[0] for p in rel})) or 'none'}"
            )

    addons, evidence, partial, uncertain = detect_addons(project, contexts)
    for name, options in addons.items():
        defined = catalog.addons.get(name, {}).get("options", {})
        options = {key: options[key] if key in options else spec["default"]
                   for key, spec in defined.items()
                   # The default of a format may not be what the project does: leave it out.
                   if key in options or ("default" in spec and "format" not in spec)}
        addons[name] = options
    ordered = manifest_tools.ordered_addons({"addons": addons}, catalog)
    report["addons"] = {name: addons[name] for name in ordered}
    report["evidence"], report["partial"] = evidence, partial
    report["uncertain"] += uncertain

    tests = project.root / "src" / "test" / "java"
    if tests.is_dir():
        report["architecture-tests"] = sorted(
            project.relative(p) for p in tests.rglob("*.java") if p.stem in ("ArchitectureTest", "ModularityTest")
        )
    return report


def describable(report: dict) -> list[str]:
    """Reasons the report cannot become a manifest; empty when it can."""
    reasons = list(report["blockers"])
    if not report["blockers"]:
        if not report["architecture"].get("base"):
            reasons.append("the base could not be recognised from the packages; ask the user")
        reasons += [f"module {m['name']}: base not recognised; ask the user" for m in report["modules"] if not m["base"]]
    return reasons


def _effective_naming(entry: dict, catalog) -> str | None:
    return entry.get("naming") or catalog.bases.get(entry.get("base"), {}).get("default_naming")


def to_toml(report: dict, catalog) -> str:
    """The manifest text. Modules name their naming only when it is not the default."""
    value = manifest_tools._toml_value
    lines = ["schema = 1", f'horreo-version = "{manifest_tools.HORREO_VERSION}"', "", "[project]"]
    lines += [f"{key} = {value(report['project'][key])}" for key in manifest_tools.PROJECT_KEYS]
    lines += ["", "[stack]"] + [f"{key} = {value(v)}" for key, v in report["stack"].items()]
    lines += ["", "[architecture]"] + [f"{key} = {value(v)}" for key, v in report["architecture"].items()]
    for module in report["modules"]:
        default = catalog.bases.get(module["base"], {}).get("default_naming")
        lines += ["", "[[modules]]"] + [
            f"{key} = {value(v)}" for key, v in module.items() if not (key == "naming" and v == default)
        ]
    for name, options in report["addons"].items():
        lines += ["", f"[addons.{name}]"] + [f"{key} = {value(v)}" for key, v in options.items()]
    return "\n".join(lines) + "\n"


def drift(manifest: dict, report: dict, catalog) -> list[str]:
    """One line per difference between the manifest and the code."""
    lines: list[str] = []
    if report["blockers"]:
        return [f"cannot compare: {reason}" for reason in report["blockers"]]
    recorded = manifest.get("architecture", {})
    found = report["architecture"]
    if recorded.get("base") != found.get("base"):
        lines.append(f"architecture.base: the manifest says {recorded.get('base')}, the packages match {found.get('base') or 'no base'}")
    elif _effective_naming(recorded, catalog) != _effective_naming(found, catalog):
        lines.append(f"architecture.naming: the manifest says {recorded.get('naming')}, the packages use {found.get('naming')}")
    if recorded.get("base") == "modular-monolith" == found.get("base"):
        modules = {m["name"]: m for m in manifest.get("modules", [])}
        detected = {m["name"]: m for m in report["modules"]}
        for name in sorted(set(modules) - set(detected)):
            lines.append(f"modules.{name}: in the manifest, but there is no package {name}")
        for name in sorted(set(detected) - set(modules)):
            lines.append(f"modules.{name}: package {name} is not a module in the manifest")
        for name in sorted(set(modules) & set(detected)):
            want, have = modules[name], detected[name]
            if want.get("base") != have.get("base"):
                lines.append(f"modules.{name}.base: the manifest says {want.get('base')}, the packages match {have.get('base') or 'no base'}")
            elif _effective_naming(want, catalog) != _effective_naming(have, catalog):
                lines.append(f"modules.{name}.naming: the manifest says {want.get('naming')}, the packages use {have.get('naming')}")
    # Stray packages are judged against the base the manifest records, which
    # may be one the user chose for code that matches no base yet.
    strays: dict[str, list[str]] = {}
    if recorded.get("base") == "modular-monolith":
        for module in manifest.get("modules", []):
            rel = report["module-packages"].get(module["name"])
            if rel is not None:
                strays[f"module {module['name']}"] = stray_packages(
                    set(rel), module.get("base"), _effective_naming(module, catalog)
                )
    elif recorded.get("base"):
        strays["project"] = stray_packages(set(report["packages"]), recorded["base"], _effective_naming(recorded, catalog))
    for where, packages in strays.items():
        if packages:
            lines.append(f"stray packages in the {where}: {', '.join(packages)} (not part of the base)")

    recorded_addons = manifest.get("addons", {})
    for name in recorded_addons:
        if name not in report["addons"]:
            detail = report["partial"].get(name)
            lines.append(f"addons.{name}: recorded, but its pieces are not in the code" + (f" (found: {detail})" if detail else ""))
        else:
            for key, want in recorded_addons[name].items():
                have = report["addons"][name].get(key)
                if have is not None and have != want:
                    lines.append(f"addons.{name}.{key}: the manifest says {want!r}, the code uses {have!r}")
    for name in report["addons"]:
        if name not in recorded_addons:
            options = " ".join(f"--set {key}={manifest_tools._toml_value(v).strip(chr(34))}" for key, v in report["addons"][name].items())
            lines.append(
                f"addons.{name}: in the code ({'; '.join(report['evidence'][name])}), not recorded"
                + (f"; options: {options}" if options else "")
            )
    return lines


# --------------------------------------------------------------------------
# Command line
# --------------------------------------------------------------------------


def default_root() -> Path:
    """The folder of the nearest manifest here or above; the current folder if there is none anywhere."""
    try:
        manifest = manifest_tools.find_manifest()
    except manifest_tools.ManifestError:
        if manifest_tools.manifests_below(Path.cwd()):
            raise
        return Path(".")
    if manifest.parent != Path.cwd().resolve():
        print(f"using {manifest_tools._display(manifest.parent)}", file=sys.stderr)
    return manifest.parent


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Describe an existing project as a horreo manifest.")
    sub = parser.add_subparsers(dest="command", required=True)
    for name in ("detect", "propose", "drift"):
        command = sub.add_parser(name)
        command.add_argument(
            "--root", type=Path,
            help="project root (default: the folder of the nearest horreo.toml here or above, else the current folder)",
        )
        command.add_argument("--catalog", type=Path, help="catalog directory (default: next to this script)")
        if name == "drift":
            command.add_argument("--manifest", type=Path, help="manifest (default: <root>/horreo.toml)")
        if name == "propose":
            command.add_argument("--base", help="the base, when the packages match none or several")
            command.add_argument("--naming", help="the naming variant of a hexagonal base")
            command.add_argument(
                "--module", action="append", default=[], metavar="NAME=BASE[:NAMING]",
                help="the base of a module the packages do not settle (repeatable)",
            )
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    try:
        catalog = manifest_tools.load_catalog(args.catalog)
    except manifest_tools.ManifestError as error:
        print(f"error: {error}", file=sys.stderr)
        return 2
    if args.root is None:
        try:
            args.root = default_root()
        except manifest_tools.ManifestError as error:
            print(f"error: {error}", file=sys.stderr)
            return 2
    report = detect(args.root, catalog)

    if args.command == "detect":
        print(json.dumps(report, indent=2))
        return 0
    if args.command == "propose":
        if args.base:
            report["architecture"] = {"base": args.base} | ({"naming": args.naming} if args.naming else {})
        elif args.naming and report["architecture"].get("base"):
            report["architecture"]["naming"] = args.naming
        for assignment in args.module:
            name, _, spec = assignment.partition("=")
            base, _, naming = spec.partition(":")
            for module in report["modules"]:
                if module["name"] == name:
                    module["base"] = base
                    module.pop("naming", None)
                    if naming:
                        module["naming"] = naming
        reasons = describable(report)
        for line in reasons + report["uncertain"]:
            print(line, file=sys.stderr)
        if reasons:
            return 1
        print(to_toml(report, catalog), end="")
        return 0

    manifest_path = args.manifest or args.root / manifest_tools.MANIFEST_NAME
    try:
        manifest = tomllib.loads(manifest_path.read_text(encoding="utf-8"))
    except (OSError, tomllib.TOMLDecodeError) as error:
        print(f"error: cannot read {manifest_path}: {error}", file=sys.stderr)
        return 2
    lines = drift(manifest, report, catalog)
    for line in lines:
        print(line)
    for line in report["uncertain"]:
        print(f"note: {line}")
    for name, detail in report["partial"].items():
        if name not in manifest.get("addons", {}):
            print(f"note: {name} is partly there ({detail}); not an add-on of horreo's shape")
    if not lines:
        print("drift: none")
    return 1 if lines else 0


if __name__ == "__main__":
    sys.exit(main())
