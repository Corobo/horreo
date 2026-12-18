"""Shape of the automated eval suite run by `claude plugin eval`.

The suite cannot run here (it needs a signed-in agent), so this checks
what can go wrong without running it: unknown keys, a case with no
grader, a missing scaffold script, a plugin path that does not resolve
and a case that does not name the manual eval it automates.
"""

import json
import os
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SUITE = ROOT / "evals" / "automated"
PLUGIN = ROOT / "plugins" / "horreo"

PROMPT_KEYS = {
    "schema_version", "name", "description", "tags", "plugins", "runs",
    "expected_outcome", "model", "max_turns", "timeout_seconds",
    "allowed_tools", "disallowed_tools", "append_system_prompt", "env",
}
READ_ONLY_TOOLS = {
    "Read", "Glob", "Grep", "Skill", "Agent", "TodoWrite", "TaskCreate",
    "TaskGet", "TaskList", "TaskUpdate", "TaskStop",
}
GRADER_TYPES = {"regex", "tool_used", "tool_order", "file_exists", "llm", "baseline"}
FRONTMATTER = re.compile(r"\A---\n(.*?)\n---\n", re.DOTALL)
TOP_KEY = re.compile(r"^([a-z_]+):(.*)$", re.MULTILINE)


def frontmatter(path: Path) -> tuple[dict[str, str], str]:
    text = path.read_text(encoding="utf-8")
    match = FRONTMATTER.match(text)
    if not match:
        return {}, text
    keys = {key: value.strip() for key, value in TOP_KEY.findall(match.group(1))}
    return keys, text[match.end():]


def cases() -> list[Path]:
    return sorted(path.parent for path in SUITE.rglob("prompt.md"))


class AutomatedEvalsTest(unittest.TestCase):

    def test_suite_has_cases(self):
        self.assertGreaterEqual(len(cases()), 5)

    def test_prompts(self):
        for case in cases():
            with self.subTest(case=case.relative_to(SUITE)):
                keys, body = frontmatter(case / "prompt.md")
                self.assertTrue(keys, "prompt.md has no frontmatter")
                self.assertLessEqual(set(keys), PROMPT_KEYS)
                self.assertTrue(body.strip(), "the prompt is empty")
                plugins = json.loads(keys["plugins"])
                self.assertEqual([(case / p).resolve() for p in plugins], [PLUGIN])
                tools = set(re.findall(r"\w+", keys.get("allowed_tools", "")))
                self.assertLessEqual(tools, READ_ONLY_TOOLS)

    def test_each_case_names_the_eval_it_automates(self):
        for case in cases():
            with self.subTest(case=case.relative_to(SUITE)):
                text = (case / "prompt.md").read_text(encoding="utf-8")
                named = re.findall(r"evals/([\w-]+/[\w-]+\.md)", text)
                self.assertTrue(named, "the description names no evals/<skill>/<case>.md")
                for name in named:
                    self.assertTrue((ROOT / "evals" / name).is_file(), name)
                self.assertTrue(named[0].startswith(case.parent.name + "/"),
                                "the case is filed under another skill")

    def test_graders(self):
        for case in cases():
            with self.subTest(case=case.relative_to(SUITE)):
                graders = sorted((case / "graders").glob("*.md"))
                self.assertTrue(graders, "a case needs at least one grader")
                for grader in graders:
                    keys, body = frontmatter(grader)
                    self.assertIn(keys.get("type"), GRADER_TYPES, grader.name)
                    if keys["type"] == "llm":
                        self.assertTrue(body.strip(), f"{grader.name} has no criteria")

    def test_skill_grader_names_an_existing_skill(self):
        for grader in SUITE.rglob("graders/*.md"):
            for skill in re.findall(r"\(\?:\[\\w-\]\+:\)\?([\w-]+)", grader.read_text(encoding="utf-8")):
                with self.subTest(grader=grader.relative_to(SUITE)):
                    self.assertTrue((PLUGIN / "skills" / skill / "SKILL.md").is_file(), skill)

    def test_scaffold_scripts(self):
        for case_yaml in SUITE.rglob("case.yaml"):
            case = case_yaml.parent
            with self.subTest(case=case.relative_to(SUITE)):
                text = case_yaml.read_text(encoding="utf-8")
                self.assertIn('schema_version: "1.1"', text)
                self.assertIn(f"name: {case.name}\n", text)
                for script in re.findall(r"scaffold_script:\s*(\S+)", text):
                    path = case / script
                    self.assertTrue(path.is_file(), script)
                    self.assertTrue(os.access(path, os.X_OK), f"{script} is not executable")
                    for sourced in re.findall(r'/(\.\./\.\./fixtures/[\w.-]+)"', path.read_text(encoding="utf-8")):
                        self.assertTrue((case / sourced).is_file(), sourced)


if __name__ == "__main__":
    unittest.main()
