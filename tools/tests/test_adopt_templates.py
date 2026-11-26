"""adopt-project and verify-architecture write the same architecture tests as scaffold-project."""

import unittest

from support import REPO_ROOT

SKILLS = REPO_ROOT / "plugins/horreo/skills"
SCAFFOLD = SKILLS / "scaffold-project/assets/java"
COPIES = [SKILLS / name / "assets/java" for name in ("adopt-project", "verify-architecture")]


class AdoptTemplatesTest(unittest.TestCase):
    def test_architecture_tests_are_copies_of_the_scaffold_ones(self):
        for assets in COPIES:
            copies = sorted((assets / "architecture").rglob("*.java"))
            self.assertEqual(len(copies), 4, assets)
            for copy in copies:
                relative = copy.relative_to(assets / "architecture")
                with self.subTest(skill=assets.parts[-3], template=str(relative)):
                    self.assertEqual(copy.read_bytes(), (SCAFFOLD / relative).read_bytes())

    def test_every_scaffold_architecture_test_has_a_copy(self):
        for assets in COPIES:
            for template in sorted(SCAFFOLD.rglob("*.java")):
                if template.stem in ("ArchitectureTest", "ModularityTest"):
                    relative = template.relative_to(SCAFFOLD)
                    with self.subTest(skill=assets.parts[-3], template=str(relative)):
                        self.assertTrue((assets / "architecture" / relative).is_file())

    def test_namings_are_a_copy(self):
        for assets in COPIES:
            with self.subTest(skill=assets.parts[-3]):
                self.assertEqual(
                    (assets / "hexagonal-namings.toml").read_bytes(), (SCAFFOLD / "hexagonal-namings.toml").read_bytes()
                )


if __name__ == "__main__":
    unittest.main()
