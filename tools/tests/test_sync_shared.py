import os
import re
import unittest

from support import REPO_ROOT, TempDirTestCase, quiet, write

import sync_shared


class SyncSharedTest(TempDirTestCase):
    def setUp(self):
        super().setUp()
        write(self.tmp / "shared/references/conventions.md", "# Conventions\n")
        write(self.tmp / "shared/references/java/versions.md", "# Versions\n")
        script = write(self.tmp / "shared/scripts/tool.py", '#!/usr/bin/env python3\n"""Tool."""\n')
        os.chmod(script, 0o755)
        write(self.tmp / "catalog/bases.toml", "schema = 1\n")
        self.skill = self.tmp / "plugins/horreo/skills/demo"
        write(self.skill / "SKILL.md", "---\nname: demo\n---\n")

    def declare(self, *sources: str):
        write(self.skill / "shared.txt", "# shared files\n" + "\n".join(sources) + "\n")

    def test_copies_declared_files_with_header(self):
        self.declare("shared/references/conventions.md", "shared/references/java/versions.md  # nested", "catalog/bases.toml")
        changes = sync_shared.sync(self.tmp, check=False)
        self.assertEqual(len(changes), 3)
        self.assertEqual(
            (self.skill / "references/conventions.md").read_text(encoding="utf-8"),
            "<!-- synced from shared/references/conventions.md; do not edit -->\n# Conventions\n",
        )
        self.assertTrue((self.skill / "references/java/versions.md").is_file())
        self.assertEqual(
            (self.skill / "assets/catalog/bases.toml").read_text(encoding="utf-8"),
            "# synced from catalog/bases.toml; do not edit\nschema = 1\n",
        )

    def test_header_goes_after_the_shebang_and_mode_is_kept(self):
        self.declare("shared/scripts/tool.py")
        sync_shared.sync(self.tmp, check=False)
        copy = self.skill / "scripts/tool.py"
        self.assertEqual(
            copy.read_text(encoding="utf-8").splitlines()[:2],
            ["#!/usr/bin/env python3", "# synced from shared/scripts/tool.py; do not edit"],
        )
        self.assertTrue(os.access(copy, os.X_OK))

    def test_check_passes_when_in_sync(self):
        self.declare("shared/references/conventions.md")
        sync_shared.sync(self.tmp, check=False)
        self.assertEqual(sync_shared.sync(self.tmp, check=True), [])

    def test_check_reports_missing_edited_and_stale_copies(self):
        self.declare("shared/references/conventions.md", "catalog/bases.toml")
        sync_shared.sync(self.tmp, check=False)

        (self.skill / "references/conventions.md").write_text("edited by hand\n", encoding="utf-8")
        (self.skill / "assets/catalog/bases.toml").unlink()
        write(self.skill / "references/old.md", "<!-- synced from shared/references/old.md; do not edit -->\n")

        changes = sync_shared.sync(self.tmp, check=True)
        self.assertEqual(
            sorted(change.split()[0] for change in changes), ["differs", "missing", "stale"]
        )
        self.assertEqual((self.skill / "references/conventions.md").read_text(encoding="utf-8"), "edited by hand\n")

    def test_source_change_is_drift(self):
        self.declare("shared/references/conventions.md")
        sync_shared.sync(self.tmp, check=False)
        (self.tmp / "shared/references/conventions.md").write_text("# Conventions v2\n", encoding="utf-8")
        self.assertEqual(len(sync_shared.sync(self.tmp, check=True)), 1)

    def test_sync_removes_copies_no_longer_declared(self):
        self.declare("shared/references/conventions.md")
        sync_shared.sync(self.tmp, check=False)
        self.declare()
        sync_shared.sync(self.tmp, check=False)
        self.assertFalse((self.skill / "references/conventions.md").exists())

    def test_own_files_are_never_touched(self):
        own = write(self.skill / "references/java.md", "# Java\n")
        self.declare("shared/references/conventions.md")
        sync_shared.sync(self.tmp, check=False)
        self.assertEqual(own.read_text(encoding="utf-8"), "# Java\n")

    def test_invalid_declarations(self):
        for source in ("shared/references/ghost.md", "tools/sync_shared.py", "README.md"):
            with self.subTest(source=source):
                self.declare(source)
                with self.assertRaises(sync_shared.SyncError):
                    sync_shared.sync(self.tmp, check=True)

    def test_unsupported_file_type(self):
        write(self.tmp / "shared/references/data.json", "{}\n")
        self.declare("shared/references/data.json")
        with self.assertRaises(sync_shared.SyncError):
            sync_shared.sync(self.tmp, check=True)

    def test_command_line_exit_codes(self):
        self.declare("shared/references/conventions.md")
        root = ["--root", str(self.tmp)]
        self.assertEqual(quiet(sync_shared.main, ["--check", *root]), 1)
        self.assertEqual(quiet(sync_shared.main, root), 0)
        self.assertEqual(quiet(sync_shared.main, ["--check", *root]), 0)
        self.declare("nope/x.md")
        self.assertEqual(quiet(sync_shared.main, ["--check", *root]), 2)


class SyncedReferencesTest(unittest.TestCase):
    """A shared reference copied into a skill names no other shared reference the skill lacks."""

    def test_named_shared_references_are_in_the_skill(self):
        shared = {path.name for path in (REPO_ROOT / "shared/references").rglob("*.md")}
        missing = []
        for skill in sorted((REPO_ROOT / sync_shared.SKILL_ROOTS[0]).iterdir()):
            sources = [s for s in sync_shared.declared_sources(skill) if s.startswith("shared/references/")]
            present = {path.name for path in skill.rglob("*.md")}
            for source in sources:
                text = (REPO_ROOT / source).read_text(encoding="utf-8")
                for name in sorted(shared - present):
                    if re.search(rf"(?<![\w/.-]){re.escape(name)}", text):
                        missing.append(f"{skill.name}: {source} names {name}")
        self.assertEqual(missing, [])


if __name__ == "__main__":
    unittest.main()
