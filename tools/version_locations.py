"""Where each pinned Java version is written, shared by the version test and bump_version.py.

Each component of `shared/references/java/versions.md` that is pinned in
files maps to a regular expression whose first group is the version.
"""

from __future__ import annotations

import re
from pathlib import Path

VERSIONS = "shared/references/java/versions.md"
SKILLS = "plugins/horreo/skills"
TEMPLATE_POM = f"{SKILLS}/scaffold-project/assets/java/base/pom.xml"
TEMPLATE_WRAPPER = f"{SKILLS}/scaffold-project/assets/java/base/.mvn/wrapper/maven-wrapper.properties"

PARENT_RE = re.compile(r"<artifactId>spring-boot-starter-parent</artifactId>\s*<version>([^<]+)</version>")
ARCHUNIT_RE = re.compile(r"<archunit.version>([^<]+)</archunit.version>")
MAVEN_RE = re.compile(r"apache-maven-([\d.]+)-bin\.zip")
WRAPPER_RE = re.compile(r"wrapperVersion=([\d.]+)")
WRAPPER_PLUGIN_RE = re.compile(r"maven-wrapper-plugin:(\d[\w.-]*):wrapper")

# Pinned as a Maven property or as plugin coordinates, in poms and in references.
PROPERTY_RES = {
    "ArchUnit": ARCHUNIT_RE,
    "OpenAPI Generator": re.compile(r"<openapi-generator.version>([^<]+)</openapi-generator.version>"),
    "ShedLock": re.compile(r"<shedlock.version>([^<]+)</shedlock.version>"),
    "Spring Modulith": re.compile(r"<spring-modulith.version>([^<]+)</spring-modulith.version>"),
    "OpenRewrite Maven plugin": re.compile(r"rewrite-maven-plugin:(\d[\w.-]*):run"),
    "rewrite-spring": re.compile(r"rewrite-spring:(\d[\w.-]*)"),
    "Maven Wrapper": WRAPPER_PLUGIN_RE,
    "rewrite-migrate-java": re.compile(r"rewrite-migrate-java:(\d[\w.-]*)"),
}

# The Maven distribution URL names the version twice: in the directory and in the file.
MAVEN_DIRECTORY_RE = re.compile(r"apache-maven/([\d.]+)/apache-maven-")

# Everything bump_version.py can change, with every pattern that pins it.
COMPONENTS = {
    "Spring Boot": (PARENT_RE,),
    "Maven": (MAVEN_RE, MAVEN_DIRECTORY_RE),
    **{component: (pattern,) for component, pattern in PROPERTY_RES.items()},
    "Maven Wrapper": (WRAPPER_RE, WRAPPER_PLUGIN_RE),
}

SYNCED_MARKER = "synced from "


def is_synced_copy(path: Path) -> bool:
    """True for a file written by sync_shared.py, which must never be edited."""
    with path.open(encoding="utf-8") as handle:
        head = handle.readline() + handle.readline()
    return SYNCED_MARKER in head and "do not edit" in head


def candidate_files(root: Path) -> list[Path]:
    """Files that may pin a version: examples, skill files and shared references, without synced copies."""
    examples = root / "examples"
    files = sorted(examples.glob("*/pom.xml")) + sorted(examples.glob("*/.mvn/wrapper/maven-wrapper.properties"))
    for pattern in ("*.md", "*.xml", "*.properties"):
        files += sorted((root / SKILLS).rglob(pattern))
    files += sorted((root / "shared/references").rglob("*.md"))
    return [path for path in files if path.is_file() and not is_synced_copy(path)]
