"""Tests for bump_version.py."""

import io
import contextlib

from support import TempDirTestCase, quiet, write

import bump_version
import sync_shared

VERSIONS = """
    # Java versions

    | Component | Version | Notes |
    |---|---|---|
    | Spring Boot | 4.2.0 | parent |
    | OpenAPI Generator | 7.28.0 | plugin |
    """

POM = """
    <parent>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>{boot}</version>
    </parent>
    <openapi-generator.version>{openapi}</openapi-generator.version>
    """


class BumpVersionTest(TempDirTestCase):
    def setUp(self):
        super().setUp()
        write(self.tmp / "shared/references/java/versions.md", VERSIONS)
        write(self.tmp / "examples/demo/pom.xml", POM.format(boot="4.2.0", openapi="7.28.0"))
        write(self.tmp / "examples/legacy/pom.xml", POM.format(boot="2.7.18", openapi="7.28.0"))
        skill = self.tmp / "plugins/horreo/skills/add-rest-api"
        write(skill / "shared.txt", "shared/references/java/versions.md\n")
        write(skill / "references/java.md", "<openapi-generator.version>7.28.0</openapi-generator.version>\n")
        write(self.tmp / "evals/case.md", "Expect OpenAPI Generator 7.28.0 in the pom.\n")
        sync_shared.sync(self.tmp, check=False)

    def read(self, relative):
        return (self.tmp / relative).read_text(encoding="utf-8")

    def test_rewrites_the_table_the_pins_and_the_synced_copies(self):
        changed, leftovers = bump_version.bump(self.tmp, "OpenAPI Generator", "7.29.0", dry_run=False)
        self.assertEqual(
            changed,
            [
                "examples/demo/pom.xml",
                "examples/legacy/pom.xml",
                "plugins/horreo/skills/add-rest-api/references/java.md",
                "shared/references/java/versions.md",
            ],
        )
        self.assertIn("| OpenAPI Generator | 7.29.0 |", self.read("shared/references/java/versions.md"))
        self.assertIn("7.29.0", self.read("plugins/horreo/skills/add-rest-api/references/java/versions.md"))
        self.assertEqual(sync_shared.sync(self.tmp, check=True), [])
        self.assertEqual(leftovers, ["evals/case.md:1: Expect OpenAPI Generator 7.28.0 in the pom."])

    def test_leaves_pins_to_other_versions_alone(self):
        bump_version.bump(self.tmp, "Spring Boot", "4.2.1", dry_run=False)
        self.assertIn("<version>4.2.1</version>", self.read("examples/demo/pom.xml"))
        self.assertIn("<version>2.7.18</version>", self.read("examples/legacy/pom.xml"))

    def test_rewrites_both_versions_in_the_maven_distribution_url(self):
        url = "distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/{0}/apache-maven-{0}-bin.zip\n"
        write(self.tmp / "examples/demo/.mvn/wrapper/maven-wrapper.properties", url.format("3.10.2"))
        versions = self.tmp / "shared/references/java/versions.md"
        versions.write_text(versions.read_text(encoding="utf-8") + "| Maven | 3.10.2 | wrapper |\n", encoding="utf-8")
        _, leftovers = bump_version.bump(self.tmp, "Maven", "3.10.3", dry_run=False)
        self.assertEqual(self.read("examples/demo/.mvn/wrapper/maven-wrapper.properties"), url.format("3.10.3"))
        self.assertEqual(leftovers, [])

    def test_rewrites_the_wrapper_settings_and_the_command_that_adds_it(self):
        properties = "wrapperVersion={}\n"
        command = "mvn -N org.apache.maven.plugins:maven-wrapper-plugin:{}:wrapper\n"
        write(self.tmp / "examples/demo/.mvn/wrapper/maven-wrapper.properties", properties.format("3.3.4"))
        write(self.tmp / "plugins/horreo/skills/upgrade/references/java.md", command.format("3.3.4"))
        versions = self.tmp / "shared/references/java/versions.md"
        versions.write_text(versions.read_text(encoding="utf-8") + "| Maven Wrapper | 3.3.4 | |\n", encoding="utf-8")
        _, leftovers = bump_version.bump(self.tmp, "Maven Wrapper", "3.4.0", dry_run=False)
        self.assertEqual(self.read("examples/demo/.mvn/wrapper/maven-wrapper.properties"), properties.format("3.4.0"))
        self.assertEqual(self.read("plugins/horreo/skills/upgrade/references/java.md"), command.format("3.4.0"))
        self.assertEqual(leftovers, [])

    def test_dry_run_writes_nothing(self):
        before = self.read("examples/demo/pom.xml")
        changed, _ = bump_version.bump(self.tmp, "Spring Boot", "4.2.1", dry_run=True)
        self.assertIn("examples/demo/pom.xml", changed)
        self.assertEqual(self.read("examples/demo/pom.xml"), before)

    def test_same_version_changes_nothing(self):
        self.assertEqual(bump_version.bump(self.tmp, "Spring Boot", "4.2.0", dry_run=False), ([], []))

    def test_rejects_unknown_components_and_bad_versions(self):
        self.assertEqual(quiet(bump_version.main, ["Nope", "1.0", "--root", str(self.tmp)]), 2)
        self.assertEqual(quiet(bump_version.main, ["Spring Boot", "latest", "--root", str(self.tmp)]), 2)

    def test_command_line_reports_the_files(self):
        output = io.StringIO()
        with contextlib.redirect_stdout(output):
            code = bump_version.main(["Spring Boot", "4.2.1", "--dry-run", "--root", str(self.tmp)])
        self.assertEqual(code, 0)
        self.assertIn("would change 2 file(s)", output.getvalue())
