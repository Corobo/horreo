"""The plugin version and the changelog must agree."""

import json
import re
import unittest

from support import REPO_ROOT

import horreo_manifest

PLUGIN = REPO_ROOT / "plugins/horreo/.claude-plugin/plugin.json"
CHANGELOG = REPO_ROOT / "CHANGELOG.md"
RELEASE_RE = re.compile(r"^## \[(\d+\.\d+\.\d+)\] - \d{4}-\d{2}-\d{2}$", re.MULTILINE)
LINK_RE = re.compile(r"^\[(\d+\.\d+\.\d+)\]: https://github\.com/Corobo/horreo/releases/tag/v\1$", re.MULTILINE)


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        self.changelog = CHANGELOG.read_text(encoding="utf-8")
        self.releases = RELEASE_RE.findall(self.changelog)

    def test_plugin_version_is_the_latest_release(self):
        self.assertTrue(self.releases, "no release heading in CHANGELOG.md")
        version = json.loads(PLUGIN.read_text(encoding="utf-8"))["version"]
        self.assertEqual(version, self.releases[0])

    def test_manifest_script_records_the_plugin_version(self):
        version = json.loads(PLUGIN.read_text(encoding="utf-8"))["version"]
        self.assertEqual(horreo_manifest.HORREO_VERSION, version)

    def test_unreleased_section_comes_first(self):
        self.assertLess(self.changelog.index("## [Unreleased]"), self.changelog.index(f"## [{self.releases[0]}]"))

    def test_releases_are_newest_first_and_linked(self):
        as_tuples = [tuple(int(part) for part in version.split(".")) for version in self.releases]
        self.assertEqual(as_tuples, sorted(as_tuples, reverse=True))
        self.assertEqual(sorted(LINK_RE.findall(self.changelog)), sorted(self.releases))


if __name__ == "__main__":
    unittest.main()
