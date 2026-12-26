import unittest

from support import REPO_ROOT, TempDirTestCase, write

import validate_skills

SKILL = """
    ---
    name: add-widget
    description: Adds a widget to a project. Use when the user asks for a widget.
    license: Apache-2.0
    metadata:
      version: "0.1.0"
    ---

    # Add widget

    ## When to use / when not to use
    ## Preconditions
    ## Inputs to ask the user
    ## Steps
    Load [the Java reference](references/java.md).
    ## Safety
    ## Verification
    ## Finish
"""


class ValidateSkillsTest(TempDirTestCase):
    def setUp(self):
        super().setUp()
        self.skill = self.tmp / "plugins/horreo/skills/add-widget"
        self.write_skill(SKILL)
        write(self.skill / "references/java.md", "# Java\n")

    def write_skill(self, text: str):
        write(self.skill / "SKILL.md", text)

    def errors(self, distributed: bool = True) -> str:
        return "\n".join(validate_skills.validate_skill(self.skill, distributed))

    def replace(self, old: str, new: str):
        text = (self.skill / "SKILL.md").read_text(encoding="utf-8")
        self.assertIn(old, text)
        (self.skill / "SKILL.md").write_text(text.replace(old, new), encoding="utf-8")

    def test_valid_skill(self):
        self.assertEqual(self.errors(), "")

    def test_missing_skill_file(self):
        (self.skill / "SKILL.md").unlink()
        self.assertIn("SKILL.md not found", self.errors())

    def test_missing_frontmatter(self):
        self.write_skill("# Add widget\n")
        self.assertIn("must start with a '---' frontmatter block", self.errors())

    def test_name_must_match_folder(self):
        self.replace("name: add-widget", "name: add-gadget")
        self.assertIn("must equal the folder name 'add-widget'", self.errors())

    def test_name_format(self):
        for name in ("Add-Widget", "add--widget", "-add", "a" * 65):
            with self.subTest(name=name):
                self.write_skill(SKILL.replace("name: add-widget", f"name: {name}"))
                self.assertIn("lowercase letters, digits and single hyphens", self.errors())

    def test_description_limit(self):
        self.replace("Adds a widget to a project.", "x" * 1025)
        self.assertIn("(maximum 1024)", self.errors())

    def test_license_and_version_required_when_distributed(self):
        self.replace("license: Apache-2.0", "license: MIT")
        self.replace('version: "0.1.0"', "version: one")
        errors = self.errors()
        self.assertIn("license must be 'Apache-2.0'", errors)
        self.assertIn("metadata.version must be", errors)

    def test_unknown_frontmatter_key(self):
        self.replace("license: Apache-2.0", "license: Apache-2.0\nauthor: someone")
        self.assertIn("unknown frontmatter key 'author'", self.errors())

    def test_unsupported_yaml_is_reported_not_guessed(self):
        self.replace("description: Adds", "description: >\n  Adds")
        self.assertIn("unsupported", self.errors())

    def test_required_sections(self):
        self.replace("## Safety\n", "")
        self.assertIn("missing section '## Safety'", self.errors())

    def test_body_length(self):
        with (self.skill / "SKILL.md").open("a", encoding="utf-8") as handle:
            handle.write("line\n" * 500)
        self.assertIn("must be under 500", self.errors())

    def test_broken_link(self):
        (self.skill / "references/java.md").unlink()
        self.assertIn("link 'references/java.md' does not resolve", self.errors())

    def test_link_leaving_the_skill_is_rejected_even_if_it_exists(self):
        write(self.tmp / "shared/references/conventions.md", "# Conventions\n")
        self.replace("(references/java.md)", "(../../../../shared/references/conventions.md)")
        self.assertIn("leaves", self.errors())

    def test_links_in_references_are_checked(self):
        write(self.skill / "references/java.md", "See [missing](missing.md).\n")
        self.assertIn("link 'missing.md' does not resolve", self.errors())

    def test_links_in_code_are_ignored(self):
        write(self.skill / "references/java.md", "```\n[x](nope.md)\n```\nUse `[y](nope.md)`.\n")
        self.assertEqual(self.errors(), "")

    def test_empty_files_are_rejected(self):
        for name in ("references/java.md", "scripts/run.py", "assets/java/pom.xml"):
            for content in ("", " \n\t\n"):
                with self.subTest(name=name, content=content):
                    path = self.skill / name
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_text(content, encoding="utf-8")
                    expected = f"add-widget: file '{name}' is empty"
                    self.assertEqual(self.errors(), expected)
                    self.assertIn(expected, self.errors(distributed=False))
                    path.write_text("x\n", encoding="utf-8")
                    self.assertEqual(self.errors(), "")

    def test_internal_skills_only_need_the_basics(self):
        self.write_skill("---\nname: add-widget\ndescription: Internal helper.\n---\n\n# Notes\n")
        self.assertEqual(self.errors(distributed=False), "")
        self.assertIn("license must be", self.errors(distributed=True))

    def test_validate_all_walks_both_roots(self):
        write(self.tmp / ".claude/skills/helper/SKILL.md", "---\nname: helper\ndescription: Helps.\n---\n")
        self.assertEqual(validate_skills.validate_all(self.tmp), (2, []))

    def test_repository_skills_are_valid(self):
        self.assertEqual(validate_skills.validate_all(REPO_ROOT)[1], [])


if __name__ == "__main__":
    unittest.main()
