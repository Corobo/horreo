"""The triggering eval suite and the tool that writes it.

The suite cannot run here (it needs a signed-in agent). These tests
check the data file, that the generated cases are in step with it, and
that the graders really cover what the documentation says: the expected
skill, every other skill, and for a negative case every skill.
"""

import copy
import os
import re
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools"))

import triggering_cases as tool  # noqa: E402

AUTOMATED = ROOT / "evals" / "automated"
READ_ONLY_TOOLS = {"Read", "Glob", "Grep", "Skill"}
SKILLS = ["add-auth", "add-rest-api", "generate-endpoint"]


def sample() -> dict:
    return {
        "defaults": {"max_turns": 2, "timeout_seconds": 180, "allowed_tools": ["Read", "Skill"],
                     "disallowed_tools": ["Agent"]},
        "case": [
            {"name": "trigger-a", "kind": "positive", "group": "http", "state": "empty",
             "expects": ["add-auth"], "prompt": "Only admins may do this.\n"},
            {"name": "trigger-b", "kind": "positive", "group": "http", "state": "empty",
             "expects": ["add-rest-api"], "prompt": "It needs an HTTP interface.\n"},
            {"name": "trigger-c", "kind": "pair", "group": "http",
             "state": "example:java-layered-catalog",
             "expects": ["generate-endpoint"], "prompt": "One more route.\n"},
            {"name": "trigger-d", "kind": "negative", "group": "none", "state": "empty",
             "expects": [], "prompt": "What is a bean?\n"},
        ],
    }


def matching(pattern: str, skills: list[str]) -> set[str]:
    """The skills whose Skill call, plain or namespaced, the regex accepts."""
    regex = re.compile(pattern)
    found = set()
    for skill in skills:
        plain = regex.search(f'{{"skill":"{skill}"}}')
        spaced = regex.search(f'{{"skill": "horreo:{skill}", "args": ""}}')
        if plain or spaced:
            if not (plain and spaced):
                raise AssertionError(f"{skill} matches only one of its two forms")
            found.add(skill)
    return found


class TriggeringSuiteTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        cls.data = tool.load()
        cls.skills = tool.skill_names()

    def test_data_is_valid(self):
        self.assertEqual(tool.problems(self.data, self.skills), [])

    def test_generated_cases_are_in_step(self):
        self.assertEqual(tool.stale(tool.render(self.data, self.skills)), [],
                         "run python3 tools/triggering_cases.py")

    def test_every_skill_has_a_case_that_expects_only_it(self):
        alone = {case["expects"][0] for case in self.data["case"] if len(case["expects"]) == 1}
        self.assertEqual(sorted(alone), self.skills)

    def test_there_are_negative_and_pair_cases(self):
        kinds = [case["kind"] for case in self.data["case"]]
        self.assertGreaterEqual(kinds.count("negative"), 5)
        self.assertGreaterEqual(kinds.count("pair"), 7)

    def test_graders_cover_every_skill(self):
        for case in self.data["case"]:
            with self.subTest(case=case["name"]):
                graders = {g["name"]: g for g in tool.graders(case["expects"], self.skills)}
                if not case["expects"]:
                    self.assertEqual(list(graders), ["no-horreo-skill"])
                    banned = graders["no-horreo-skill"]
                    self.assertEqual((banned["min"], banned["max"]), (0, 0))
                    self.assertEqual(matching(banned["match"], self.skills), set(self.skills))
                    continue
                expected, others = graders["expected-skill"], graders["no-other-skill"]
                self.assertEqual(expected["min"], 1)
                self.assertNotIn("max", expected)
                self.assertEqual((others["min"], others["max"]), (0, 0))
                self.assertEqual(matching(expected["match"], self.skills), set(case["expects"]))
                self.assertEqual(matching(others["match"], self.skills),
                                 set(self.skills) - set(case["expects"]))

    def test_a_skill_name_is_matched_whole(self):
        pattern = re.compile(tool.skill_match(["add-rest-api"]))
        self.assertIsNone(pattern.search('{"skill":"add-rest-api-v2"}'))
        self.assertIsNone(pattern.search('{"skill":"x-add-rest-api"}'))
        self.assertIsNone(pattern.search('{"args":"add-rest-api"}'))

    def test_names_do_not_clash_with_the_other_suite(self):
        ours = {case["name"] for case in self.data["case"]}
        theirs = {path.parent.name for path in AUTOMATED.rglob("prompt.md")}
        theirs |= {path.parent.name for path in AUTOMATED.rglob("case.yaml")}
        self.assertEqual(ours & theirs, set())
        self.assertEqual([name for name in theirs if name.startswith(tool.PREFIX)], [])

    def test_cases_only_ask_for_read_only_tools(self):
        self.assertLessEqual(set(self.data["defaults"]["allowed_tools"]), READ_ONLY_TOOLS)
        self.assertIn("Skill", self.data["defaults"]["allowed_tools"])
        self.assertEqual(self.data["defaults"]["disallowed_tools"], ["Agent"])

    def test_case_files(self):
        for case in self.data["case"]:
            directory = tool.SUITE / case["name"]
            with self.subTest(case=case["name"]):
                text = (directory / "case.yaml").read_text(encoding="utf-8")
                self.assertIn('schema_version: "1.1"\n', text)
                self.assertIn(f"name: {case['name']}\n", text)
                self.assertRegex(text, r"(?m)^tags: \[triggering, ")
                plugin = re.search(r'^plugins: \["([^"]+)"\]$', text, re.MULTILINE).group(1)
                self.assertEqual((directory / plugin).resolve(), ROOT / "plugins" / "horreo")
                self.assertFalse((directory / "prompt.md").exists())
                script = directory / "start.sh"
                self.assertEqual(script.is_file(), case["state"] != tool.EMPTY)
                self.assertEqual("scaffold_script: start.sh" in text, script.is_file())
                if script.is_file():
                    self.assertTrue(os.access(script, os.X_OK), "start.sh is not executable")
                    sourced = re.search(r'/(\.\./[\w./-]+\.sh)"', script.read_text(encoding="utf-8"))
                    self.assertTrue((directory / sourced.group(1)).is_file(), sourced.group(1))


class TriggeringToolTest(unittest.TestCase):

    def problems(self, change) -> list[str]:
        data = sample()
        change(data)
        return tool.problems(data, SKILLS)

    def test_sample_is_valid(self):
        self.assertEqual(tool.problems(sample(), SKILLS), [])

    def test_prompt_must_not_name_a_skill(self):
        found = self.problems(lambda d: d["case"][0].update(prompt="Use add-auth here."))
        self.assertEqual(found, ["trigger-a: the prompt names the skill add-auth"])

    def test_expected_skill_must_exist(self):
        found = self.problems(lambda d: d["case"][2].update(expects=["generate-endpoint", "add-grpc"]))
        self.assertEqual(found, ["trigger-c: expects add-grpc, which is not a skill"])

    def test_every_skill_needs_a_case(self):
        found = self.problems(lambda d: d["case"].pop(1))
        self.assertEqual(found, ["add-rest-api: no case expects it"])

    def test_names_are_unique_and_prefixed(self):
        found = self.problems(lambda d: d["case"][1].update(name="trigger-a"))
        self.assertEqual(found, ["trigger-a: the name is used twice"])
        found = self.problems(lambda d: d["case"][3].update(name="no-skill"))
        self.assertEqual(found, ["no-skill: the name does not start with trigger-"])

    def test_only_a_negative_expects_nothing(self):
        found = self.problems(lambda d: d["case"][3].update(kind="pair"))
        self.assertEqual(found, ["trigger-d: only a negative case expects no skill"])
        found = self.problems(lambda d: d["case"][3].update(expects=["add-auth"]))
        self.assertEqual(found, ["trigger-d: only a negative case expects no skill"])

    def test_state_must_be_known(self):
        found = self.problems(lambda d: d["case"][0].update(state="somewhere"))
        self.assertEqual(found, ["trigger-a: unknown state somewhere"])
        found = self.problems(lambda d: d["case"][2].update(state="example:java-missing"))
        self.assertEqual(found, ["trigger-c: no example java-missing"])
        found = self.problems(lambda d: d["case"][2].update(state="example"))
        self.assertEqual(found, ["trigger-c: state example needs argument"])

    def test_missing_key_is_reported(self):
        found = self.problems(lambda d: d["case"][0].pop("group"))
        self.assertEqual(found[0], "trigger-a: no `group`")

    def test_either_of_two_skills_is_accepted_when_listed(self):
        data = sample()
        data["case"][2]["expects"] = ["generate-endpoint", "add-rest-api"]
        graders = {g["name"]: g for g in tool.graders(data["case"][2]["expects"], SKILLS)}
        self.assertEqual(matching(graders["expected-skill"]["match"], SKILLS),
                         {"generate-endpoint", "add-rest-api"})
        self.assertEqual(matching(graders["no-other-skill"]["match"], SKILLS), {"add-auth"})
        self.assertIn("(either is right)", tool.describe(data["case"][2]))

    def test_a_case_can_have_more_turns_than_the_default(self):
        data = sample()
        data["case"][2]["max_turns"] = 4
        files = tool.render(data, SKILLS)
        self.assertIn("  max_turns: 4\n", files["trigger-c/case.yaml"])
        self.assertIn("  max_turns: 2\n", files["trigger-a/case.yaml"])

    def test_known_failure_is_marked_in_the_description(self):
        case = copy.deepcopy(sample()["case"][0])
        case["known_failure"] = "confused with add-rest-api in 1 run of 3."
        text = tool.case_yaml(case, sample()["defaults"], SKILLS)
        self.assertIn("KNOWN FAILURE: confused with add-rest-api", " ".join(text.split()))

    def test_stale_sees_changes_missing_files_and_leftovers(self):
        files = tool.render(sample(), SKILLS)
        with tempfile.TemporaryDirectory() as tmp:
            suite = Path(tmp)
            self.assertEqual(len(tool.stale(files, suite)), len(files))
            tool.write(files, suite)
            self.assertEqual(tool.stale(files, suite), [])
            self.assertTrue(os.access(suite / "trigger-c" / "start.sh", os.X_OK))
            self.assertFalse((suite / "trigger-a" / "start.sh").exists())
            (suite / "trigger-a" / "case.yaml").write_text("edited\n", encoding="utf-8")
            (suite / "trigger-old").mkdir()
            (suite / "trigger-old" / "case.yaml").write_text("old\n", encoding="utf-8")
            self.assertEqual(tool.stale(files, suite),
                             ["trigger-a/case.yaml", "trigger-old/ (not in cases.toml)"])


if __name__ == "__main__":
    unittest.main()
