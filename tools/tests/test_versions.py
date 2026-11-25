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


if __name__ == "__main__":
    unittest.main()
