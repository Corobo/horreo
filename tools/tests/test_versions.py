"""The templates, the examples and the versions table must agree."""

import re
import unittest

from support import REPO_ROOT

TEMPLATE_POM = REPO_ROOT / "plugins/horreo/skills/scaffold-project/assets/java/base/pom.xml"
TEMPLATE_WRAPPER = TEMPLATE_POM.parent / ".mvn/wrapper/maven-wrapper.properties"
VERSIONS = REPO_ROOT / "shared/references/java/versions.md"

PARENT_RE = re.compile(r"<artifactId>spring-boot-starter-parent</artifactId>\s*<version>([^<]+)</version>")
ARCHUNIT_RE = re.compile(r"<archunit.version>([^<]+)</archunit.version>")
MAVEN_RE = re.compile(r"apache-maven-([\d.]+)-bin\.zip")
WRAPPER_RE = re.compile(r"wrapperVersion=([\d.]+)")
PROPERTY_RES = {
    "OpenAPI Generator": re.compile(r"<openapi-generator.version>([^<]+)</openapi-generator.version>"),
    "ShedLock": re.compile(r"<shedlock.version>([^<]+)</shedlock.version>"),
    "Spring Modulith": re.compile(r"<spring-modulith.version>([^<]+)</spring-modulith.version>"),
}
IMAGE_RE = re.compile(r'"((?:postgres|apache/kafka|rabbitmq)):([^"]+)"')
SKILLS = REPO_ROOT / "plugins/horreo/skills"


def versions_table() -> dict[str, str]:
    text = VERSIONS.read_text(encoding="utf-8")
    return dict(re.findall(r"^\| ([^|]+?) \| ([^|]+?) \|", text, flags=re.MULTILINE))


def image_tags() -> dict[str, str]:
    text = VERSIONS.read_text(encoding="utf-8")
    return dict(re.findall(r"^\| `([^`]+)` \| `([^`]+)` \|", text, flags=re.MULTILINE))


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

    def test_container_images_match_the_table(self):
        tags = image_tags()
        self.assertTrue(tags, "no container images in versions.md")
        files = sorted((REPO_ROOT / "examples").rglob("*.java")) + sorted(SKILLS.glob("*/references/*.md"))
        files += sorted((REPO_ROOT / "shared/references").rglob("*.md"))
        for path in files:
            for image, tag in IMAGE_RE.findall(path.read_text(encoding="utf-8")):
                with self.subTest(file=str(path.relative_to(REPO_ROOT)), image=image):
                    self.assertEqual(tag, tags[image])


if __name__ == "__main__":
    unittest.main()
