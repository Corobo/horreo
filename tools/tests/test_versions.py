"""The templates, the examples and the versions table must agree."""

import re
import tomllib
import unittest

from support import REPO_ROOT

from horreo_manifest import VERSION_RE
from version_locations import ARCHUNIT_RE, MAVEN_RE, PARENT_RE, PROPERTY_RES, WRAPPER_RE
from version_locations import TEMPLATE_POM as TEMPLATE_POM_PATH
from version_locations import VERSIONS as VERSIONS_PATH

TEMPLATE_POM = REPO_ROOT / TEMPLATE_POM_PATH
TEMPLATE_WRAPPER = TEMPLATE_POM.parent / ".mvn/wrapper/maven-wrapper.properties"
VERSIONS = REPO_ROOT / VERSIONS_PATH

IMAGES = r"postgres|apache/kafka|rabbitmq|quay\.io/keycloak/keycloak|otel/opentelemetry-collector-contrib|eclipse-temurin|minlag/mermaid-cli"
# Quoted in Java and listings, or after `image:` and `FROM` in compose files and Dockerfiles.
IMAGE_RE = re.compile(rf'(?:"|image:\s*|FROM\s+)({IMAGES}):([\w.-]+)')
ACTION_RE = re.compile(r"uses:\s*([\w-]+/[\w-]+)@([\w.-]+)")
SKILLS = REPO_ROOT / "plugins/horreo/skills"


def versions_table() -> dict[str, str]:
    text = VERSIONS.read_text(encoding="utf-8")
    return dict(re.findall(r"^\| ([^|]+?) \| ([^|]+?) \|", text, flags=re.MULTILINE))


def image_tag_set() -> dict[str, set[str]]:
    text = VERSIONS.read_text(encoding="utf-8")
    tags: dict[str, set[str]] = {}
    for image, tag in re.findall(r"^\| `([^`]+)` \| `([^`]+)` \|", text, flags=re.MULTILINE):
        tags.setdefault(image, set()).add(tag)
    return tags


def action_versions() -> dict[str, str]:
    text = VERSIONS.read_text(encoding="utf-8").split("## GitHub Actions", 1)[1]
    return dict(re.findall(r"^\| `([^`]+)` \| `([^`]+)` \|$", text, flags=re.MULTILINE))


def find(pattern: re.Pattern, path) -> str:
    match = pattern.search(path.read_text(encoding="utf-8"))
    assert match, f"{pattern.pattern} not found in {path}"
    return match.group(1)


class VersionsTest(unittest.TestCase):
    def test_versions_table_matches_the_templates(self):
        table = dict(
            re.findall(r"^\| ([^|]+?) \| ([^|]+?) \|", VERSIONS.read_text(encoding="utf-8"), flags=re.MULTILINE)
        )
        self.assertEqual(table["Spring Boot"], find(PARENT_RE, TEMPLATE_POM))
        self.assertEqual(table["ArchUnit"], find(ARCHUNIT_RE, TEMPLATE_POM))
        self.assertEqual(table["Maven"], find(MAVEN_RE, TEMPLATE_WRAPPER))
        self.assertEqual(table["Maven Wrapper"], find(WRAPPER_RE, TEMPLATE_WRAPPER))

    def test_examples_build_with_the_template_versions(self):
        examples = sorted((REPO_ROOT / "examples").glob("*/pom.xml"))
        self.assertTrue(examples, "no examples found")
        for pom in examples:
            with self.subTest(example=pom.parent.name):
                self.assertEqual(find(PARENT_RE, pom), find(PARENT_RE, TEMPLATE_POM))
                self.assertEqual(find(ARCHUNIT_RE, pom), find(ARCHUNIT_RE, TEMPLATE_POM))
                wrapper = pom.parent / ".mvn/wrapper/maven-wrapper.properties"
                self.assertEqual(find(MAVEN_RE, wrapper), find(MAVEN_RE, TEMPLATE_WRAPPER))


    def test_pinned_plugins_and_libraries_match_the_table(self):
        table = versions_table()
        files = sorted((REPO_ROOT / "examples").glob("*/pom.xml")) + sorted(SKILLS.glob("*/references/*.md"))
        files += sorted((REPO_ROOT / "shared/references").rglob("*.md"))
        for path in files:
            text = path.read_text(encoding="utf-8")
            for component, pattern in PROPERTY_RES.items():
                for found in pattern.findall(text):
                    with self.subTest(file=str(path.relative_to(REPO_ROOT)), component=component):
                        self.assertEqual(found, table[component])

    def test_components_a_project_may_choose_have_a_row(self):
        catalog = tomllib.loads((REPO_ROOT / "catalog/bases.toml").read_text(encoding="utf-8"))
        rows = {**versions_table(), **{image: min(tags) for image, tags in image_tag_set().items()}}
        documented = VERSIONS.read_text(encoding="utf-8").split("## A project's own versions", 1)[1].split("\n## ", 1)[0]
        for name, component in catalog["languages"]["java"]["components"].items():
            with self.subTest(component=name):
                self.assertIn(component["row"], rows)
                self.assertRegex(rows[component["row"]], VERSION_RE)
                self.assertIn(f"`{name}`", documented)
                if "major" in component:
                    self.assertEqual(rows[component["row"]].split(".")[0], str(component["major"]))

    def test_container_images_match_the_table(self):
        tags = image_tag_set()
        self.assertTrue(tags, "no container images in versions.md")
        examples = REPO_ROOT / "examples"
        files = sorted(examples.rglob("*.java")) + sorted(examples.glob("*/compose.yaml"))
        files += sorted(examples.glob("*/Dockerfile")) + sorted(SKILLS.glob("*/references/*.md"))
        files += sorted((REPO_ROOT / "shared/references").rglob("*.md"))
        for path in files:
            for image, tag in IMAGE_RE.findall(path.read_text(encoding="utf-8")):
                with self.subTest(file=str(path.relative_to(REPO_ROOT)), image=image):
                    self.assertIn(tag, tags[image])

    def test_actions_in_generated_workflows_match_the_table(self):
        actions = action_versions()
        self.assertTrue(actions, "no GitHub Actions in versions.md")
        files = sorted((REPO_ROOT / "examples").glob("*/.github/workflows/*.yml"))
        files += sorted(SKILLS.glob("*/references/*.md"))
        for path in files:
            for action, version in ACTION_RE.findall(path.read_text(encoding="utf-8")):
                with self.subTest(file=str(path.relative_to(REPO_ROOT)), action=action):
                    self.assertEqual(version, actions[action])

    def test_repository_workflows_use_the_same_actions(self):
        actions = action_versions()
        for path in sorted((REPO_ROOT / ".github/workflows").glob("*.yml")):
            for action, version in ACTION_RE.findall(path.read_text(encoding="utf-8")):
                if action in actions:
                    with self.subTest(file=str(path.relative_to(REPO_ROOT)), action=action):
                        self.assertEqual(version, actions[action])


if __name__ == "__main__":
    unittest.main()
