"""Tests for the link checker and the attribution guards."""

import subprocess
import unittest

from support import REPO_ROOT, TempDirTestCase, quiet, write

import check_links
import mdlinks

HOOK = REPO_ROOT / ".githooks" / "commit-msg"
HISTORY_CHECK = REPO_ROOT / "tools" / "check_no_ai_attribution.sh"

# Built at runtime so this file never contains a literal attribution trailer.
TRAILERS = (
    "Co-Authored-" + "By: Someone <someone@example.com>",
    "co-authored-" + "by: someone <someone@example.com>",
    "Generated with " + "[Claude Code](https://example.com)",
    "Claude-" + "Session: abc123",
)


class LinksTest(TempDirTestCase):
    def test_reports_only_broken_relative_links(self):
        write(self.tmp / "docs/other.md", "# Other\n")
        page = write(
            self.tmp / "docs/page.md",
            """
            [ok](other.md) [anchor](other.md#section) [same page](#top)
            [external](https://example.com) [mail](mailto:a@example.com)
            ![image](missing.png)
            [broken](nope.md "title")
            """,
        )
        problems = mdlinks.broken_links(page)
        self.assertEqual(len(problems), 2)
        self.assertIn("missing.png", problems[0])
        self.assertIn("nope.md", problems[1])

    def test_checker_skips_templates_and_build_output(self):
        write(self.tmp / "README.md", "[docs](docs/index.md)\n")
        write(self.tmp / "docs/index.md", "# Docs\n")
        write(self.tmp / "skills/demo/assets/java/README.md", "[x]({{projectName}}.md)\n")
        write(self.tmp / "examples/demo/target/site.md", "[x](gone.md)\n")
        self.assertEqual(quiet(check_links.main, ["--root", str(self.tmp)]), 0)

        write(self.tmp / "docs/index.md", "[x](gone.md)\n")
        self.assertEqual(quiet(check_links.main, ["--root", str(self.tmp)]), 1)


class CommitMessageHookTest(TempDirTestCase):
    def run_hook(self, message: str) -> int:
        message_file = self.tmp / "COMMIT_EDITMSG"
        message_file.write_text(message, encoding="utf-8")
        return subprocess.run([str(HOOK), str(message_file)], capture_output=True).returncode

    def test_accepts_a_clean_message(self):
        self.assertEqual(self.run_hook("feat(skills): add scaffold-project\n\nBody.\n"), 0)

    def test_rejects_attribution(self):
        for trailer in TRAILERS:
            with self.subTest(trailer=trailer):
                self.assertEqual(self.run_hook(f"feat: something\n\n{trailer}\n"), 1)

    def test_ignores_git_comment_lines(self):
        self.assertEqual(self.run_hook(f"feat: something\n# {TRAILERS[0]}\n"), 0)


class HistoryCheckTest(TempDirTestCase):
    def git(self, *args: str):
        subprocess.run(
            ["git", "-c", "user.name=Test", "-c", "user.email=test@example.com", "-c", "core.hooksPath=/dev/null", *args],
            cwd=self.tmp,
            check=True,
            capture_output=True,
        )

    def check(self) -> int:
        return subprocess.run([str(HISTORY_CHECK)], cwd=self.tmp, capture_output=True).returncode

    def test_passes_on_clean_history_and_fails_on_attribution(self):
        self.git("init", "-q")
        self.assertEqual(self.check(), 0)  # no commits yet
        self.git("commit", "-q", "--allow-empty", "-m", "feat: first")
        self.assertEqual(self.check(), 0)
        self.git("commit", "-q", "--allow-empty", "-m", f"feat: second\n\n{TRAILERS[0]}")
        self.git("commit", "-q", "--allow-empty", "-m", "feat: third")
        self.assertEqual(self.check(), 1)


if __name__ == "__main__":
    unittest.main()
