"""Tests for tools/check_external.py. Nothing here touches the network."""

from __future__ import annotations

import http.client
import socket
import unittest
import urllib.error

from support import REPO_ROOT, TempDirTestCase, quiet, write

import check_external
from check_external import (
    check_actions,
    check_links,
    check_url,
    clean_url,
    collect_actions,
    collect_links,
    compare_actions,
    iter_table,
    iter_urls,
    iter_uses,
    latest_with_retries,
    major,
    parse_uses,
    skip_reason,
)


def no_sleep(_seconds):
    pass


def answering(statuses):
    """A fetcher that answers each (url, method) from a dict; a list is consumed in order."""
    calls = []

    def fetch(url, method):
        calls.append((url, method))
        answer = statuses[(url, method)] if (url, method) in statuses else statuses[url]
        if isinstance(answer, list):
            answer = answer.pop(0)
        if isinstance(answer, BaseException):
            raise answer
        return answer

    fetch.calls = calls
    return fetch


def dns_error():
    return urllib.error.URLError(socket.gaierror(socket.EAI_NONAME, "unknown host"))


def api_error(code, message):
    """What urllib raises for an error status, without the response to close."""
    error = OSError(f"HTTP Error {code}: {message}")
    error.code = code
    return error


class UrlExtractionTest(unittest.TestCase):
    def test_finds_inline_reference_autolink_bare_and_html_urls(self):
        text = "\n".join(
            [
                "See [the spec](https://a.example.org/spec) and <https://b.example.org/x>.",
                "[ref]: https://c.example.org/compare/v1...HEAD",
                'Bare https://d.example.org/page, then <img src="https://e.example.org/i.svg">',
                "[![badge](https://f.example.org/b.svg)](https://f.example.org/run)",
            ]
        )
        self.assertEqual(
            list(iter_urls(text)),
            [
                (1, "https://a.example.org/spec"),
                (1, "https://b.example.org/x"),
                (2, "https://c.example.org/compare/v1...HEAD"),
                (3, "https://d.example.org/page"),
                (3, "https://e.example.org/i.svg"),
                (4, "https://f.example.org/b.svg"),
                (4, "https://f.example.org/run"),
            ],
        )

    def test_ignores_code(self):
        text = "Run `curl https://a.example.org`.\n```sh\ncurl https://b.example.org\n```\nhttps://c.example.org\n"
        self.assertEqual(list(iter_urls(text)), [(5, "https://c.example.org")])

    def test_clean_url_keeps_balanced_parentheses(self):
        self.assertEqual(clean_url("https://x.org/a_(b)"), "https://x.org/a_(b)")
        self.assertEqual(clean_url("https://x.org/a)."), "https://x.org/a")
        self.assertEqual(clean_url("https://x.org/a/**"), "https://x.org/a/")


class SkipReasonTest(unittest.TestCase):
    def test_public_urls_are_checked(self):
        for url in ("https://github.com/actions/checkout", "https://semver.org/spec/v2.0.0.html", "https://x.org/a%20b"):
            self.assertIsNone(skip_reason(url), url)

    def test_skips_what_is_not_a_public_page(self):
        cases = {
            "http://localhost:8080/health": "not a public host",
            "http://127.0.0.1:4318": "not a public host",
            "http://[::1]:8080": "not a public host",
            "http://keycloak:8080/realms/shop": "not a public host",
            "https://example.com/docs": "not a public host",
            "https://api.example.org": "not a public host",
            "https://shop.test/orders": "not a public host",
            "https://github.com/{{owner}}/{{repo}}": "placeholder",
            "https://github.com/<owner>/repo": "placeholder",
            "http://%s:%d": "placeholder",
            "https://host/${PATH}": "placeholder",
            "https://www.linkedin.com/in/someone/": "host refuses automated clients",
        }
        for url, reason in cases.items():
            self.assertEqual(skip_reason(url), reason, url)


class CollectLinksTest(TempDirTestCase):
    def test_deduplicates_keeps_every_place_and_drops_fragments(self):
        write(self.tmp / "README.md", "[a](https://a.org/x#one)\n\n[b](http://localhost:8080)\n")
        write(self.tmp / "docs/guide.md", "<https://a.org/x#two> and https://b.org\n")
        write(self.tmp / "skill/assets/java/README.md", "[t](https://template.org)\n")
        write(self.tmp / "target/out.md", "[t](https://build.org)\n")
        write(self.tmp / "notes.txt", "https://not-markdown.org\n")

        scan = collect_links(self.tmp)

        self.assertEqual(
            scan.urls,
            {"https://a.org/x": ["README.md:1", "docs/guide.md:1"], "https://b.org": ["docs/guide.md:1"]},
        )
        self.assertEqual(scan.skipped, {"http://localhost:8080": "not a public host"})
        self.assertEqual(scan.files, 2)


class CheckUrlTest(unittest.TestCase):
    def test_head_is_enough_when_it_answers(self):
        fetch = answering({"https://a.org": 200})
        self.assertEqual(check_url("https://a.org", fetch, no_sleep), ("ok", "HTTP 200"))
        self.assertEqual(fetch.calls, [("https://a.org", "HEAD")])

    def test_falls_back_to_get_when_head_is_refused(self):
        fetch = answering({("https://a.org", "HEAD"): 405, ("https://a.org", "GET"): 200})
        self.assertEqual(check_url("https://a.org", fetch, no_sleep)[0], "ok")
        self.assertEqual([method for _, method in fetch.calls], ["HEAD", "GET"])

    def test_falls_back_to_get_when_head_fails(self):
        fetch = answering({("https://a.org", "HEAD"): ConnectionResetError("reset"), ("https://a.org", "GET"): 200})
        self.assertEqual(check_url("https://a.org", fetch, no_sleep)[0], "ok")

    def test_not_found_is_broken_without_retries(self):
        for status in (404, 410):
            fetch = answering({"https://a.org": status})
            self.assertEqual(check_url("https://a.org", fetch, no_sleep), ("broken", f"HTTP {status}"))
            self.assertEqual(len(fetch.calls), 2)  # HEAD and GET, once

    def test_temporary_failures_are_retried_and_end_as_warnings(self):
        for status in (401, 403, 429, 500, 503, 999):
            waits = []
            fetch = answering({"https://a.org": status})
            self.assertEqual(check_url("https://a.org", fetch, waits.append), ("warning", f"HTTP {status}"))
            self.assertEqual(len(fetch.calls), 6)
            self.assertEqual(waits, [2, 4])

    def test_recovers_after_a_temporary_failure(self):
        fetch = answering({"https://a.org": [503, 503, 200]})
        self.assertEqual(check_url("https://a.org", fetch, no_sleep)[0], "ok")

    def test_timeout_is_a_warning(self):
        fetch = answering({"https://a.org": TimeoutError("timed out")})
        outcome, detail = check_url("https://a.org", fetch, no_sleep)
        self.assertEqual(outcome, "warning")
        self.assertIn("TimeoutError", detail)

    def test_a_garbled_response_is_a_warning(self):
        fetch = answering({"https://a.org": http.client.BadStatusLine("x")})
        outcome, detail = check_url("https://a.org", fetch, no_sleep)
        self.assertEqual(outcome, "warning")
        self.assertIn("BadStatusLine", detail)

    def test_unknown_host_is_broken_after_retries(self):
        fetch = answering({"https://a.org": dns_error()})
        self.assertEqual(check_url("https://a.org", fetch, no_sleep), ("broken", "host does not resolve"))
        self.assertEqual(len(fetch.calls), 3)


class CheckLinksTest(TempDirTestCase):
    def test_fails_only_on_broken_links_and_fetches_each_url_once(self):
        write(self.tmp / "a.md", "[ok](https://ok.org) [gone](https://gone.org) [busy](https://busy.org)\n")
        write(self.tmp / "b.md", "[ok](https://ok.org)\n")
        fetch = answering({"https://ok.org": 200, "https://gone.org": 404, "https://busy.org": 429})
        self.assertEqual(quiet(check_links, self.tmp, fetch, no_sleep), 1)
        self.assertEqual(fetch.calls.count(("https://ok.org", "HEAD")), 1)

        fetch = answering({"https://ok.org": 200, "https://gone.org": 200, "https://busy.org": 429})
        self.assertEqual(quiet(check_links, self.tmp, fetch, no_sleep), 0)


class ActionsExtractionTest(unittest.TestCase):
    def test_parse_uses(self):
        self.assertEqual(parse_uses("actions/checkout@v7"), ("actions/checkout", "v7"))
        self.assertEqual(parse_uses("github/codeql-action/init@v3"), ("github/codeql-action", "v3"))
        self.assertEqual(parse_uses("org/repo/.github/workflows/ci.yml@main"), ("org/repo", "main"))
        for value in ("./.github/actions/local", "docker://alpine:3.20", "actions/checkout", "checkout@v7"):
            self.assertIsNone(parse_uses(value), value)

    def test_iter_uses_reads_steps_jobs_and_code_blocks(self):
        text = "\n".join(
            [
                "```yaml",
                "    steps:",
                "      - uses: actions/checkout@v7",
                "      - name: Build",
                '        uses: "docker/build-push-action@v7.1.0"  # image',
                "      - uses: ./local",
                "  call:",
                "    uses: org/repo/.github/workflows/ci.yml@v2",
                "```",
                "Use values no other test uses: actions/fake@v1",
            ]
        )
        self.assertEqual(
            list(iter_uses(text)),
            [(3, "actions/checkout", "v7"), (5, "docker/build-push-action", "v7.1.0"), (8, "org/repo", "v2")],
        )

    def test_iter_table_reads_only_the_actions_section(self):
        text = "\n".join(
            [
                "## Images",
                "| `library/postgres` | `18` |",
                "## GitHub Actions",
                "| Action | Version |",
                "|---|---|",
                "| `actions/checkout` | `v7` |",
                "## Other",
                "| `actions/ignored` | `v1` |",
            ]
        )
        self.assertEqual(list(iter_table(text)), [(6, "actions/checkout", "v7")])

    def test_major(self):
        self.assertEqual([major(ref) for ref in ("v7", "v7.0.1", "7.2", "v10")], [7, 7, 7, 10])
        for ref in ("main", "11bd71901bbe5b1630ceea73d27597364c9af683", "v7-beta", ""):
            self.assertIsNone(major(ref), ref)


class CollectActionsTest(TempDirTestCase):
    def test_collects_workflows_references_and_the_table(self):
        write(self.tmp / ".github/workflows/ci.yml", "jobs:\n  a:\n    steps:\n      - uses: actions/checkout@v7\n")
        write(self.tmp / "skills/x/references/java.md", "```yaml\n- uses: actions/checkout@v7\n- uses: a/b@v2\n```\n")
        write(self.tmp / check_external.VERSIONS_TABLE, "## GitHub Actions\n\n| `a/b` | `v1` |\n")
        self.assertEqual(
            collect_actions(self.tmp),
            {
                ("actions/checkout", "v7"): [".github/workflows/ci.yml:4", "skills/x/references/java.md:2"],
                ("a/b", "v1"): ["shared/references/java/versions.md:3"],
                ("a/b", "v2"): ["skills/x/references/java.md:3"],
            },
        )

    def test_this_repository_pins_the_actions_the_table_lists(self):
        pins = collect_actions(REPO_ROOT)
        table = {(repo, ref) for (repo, ref), places in pins.items() if any(check_external.VERSIONS_TABLE in p for p in places)}
        self.assertIn("actions/checkout", {repo for repo, _ in table})
        self.assertTrue(any(".github/workflows/" in place for places in pins.values() for place in places))


class CompareActionsTest(unittest.TestCase):
    def test_reports_a_newer_major_and_nothing_else(self):
        pins = {
            ("a/current", "v7"): ["w.yml:1"],
            ("a/minor-behind", "v6.1.0"): ["w.yml:2"],
            ("a/old", "v3"): ["w.yml:3", "x.md:9"],
            ("a/ahead", "v9"): ["w.yml:4"],
            ("a/branch", "main"): ["w.yml:5"],
            ("a/unknown", "v1"): ["w.yml:6"],
            ("a/odd", "v1"): ["w.yml:7"],
        }
        releases = {
            "a/current": ("v7.0.1", None),
            "a/minor-behind": ("v6.3.0", None),
            "a/old": ("v7.0.1", None),
            "a/ahead": ("v8.0.0", None),
            "a/branch": ("v2.0.0", None),
            "a/unknown": (None, "HTTPError: 403"),
            "a/odd": ("release-2026", None),
        }
        outdated, warnings = compare_actions(pins, releases)
        self.assertEqual(outdated, [("a/old@v3: latest release is v7.0.1", ["w.yml:3", "x.md:9"])])
        self.assertEqual(
            [message for message, _ in warnings],
            [
                "a/branch@main: not pinned to a version",
                "a/odd@v1: latest release release-2026 is not a version",
                "a/unknown@v1: latest release unknown (HTTPError: 403)",
            ],
        )


class LatestReleaseTest(TempDirTestCase):
    def test_retries_then_gives_up_with_the_reason(self):
        calls = []

        def failing(repo):
            calls.append(repo)
            raise api_error(403, "rate limit exceeded")

        tag, problem = latest_with_retries("a/b", failing, no_sleep)
        self.assertIsNone(tag)
        self.assertIn("403", problem)
        self.assertEqual(len(calls), 3)

    def test_a_repository_without_releases_is_not_retried(self):
        calls = []

        def missing(repo):
            calls.append(repo)
            raise api_error(404, "Not Found")

        self.assertEqual(latest_with_retries("a/b", missing, no_sleep), (None, "no published release"))
        self.assertEqual(len(calls), 1)

    def test_check_actions_asks_once_per_repository_and_fails_when_outdated(self):
        write(self.tmp / ".github/workflows/a.yml", "- uses: actions/checkout@v6\n- uses: actions/setup-java@v6\n")
        write(self.tmp / ".github/workflows/b.yml", "- uses: actions/checkout@v6\n")
        asked = []

        def latest(repo):
            asked.append(repo)
            return {"actions/checkout": "v7.0.1", "actions/setup-java": "v6.3.0"}[repo]

        self.assertEqual(quiet(check_actions, self.tmp, latest, no_sleep), 1)
        self.assertEqual(asked, ["actions/checkout", "actions/setup-java"])
        self.assertEqual(quiet(check_actions, self.tmp, lambda repo: "v6.9.0", no_sleep), 0)

    def test_a_garbled_api_response_is_reported_not_raised(self):
        def garbled(repo):
            raise http.client.IncompleteRead(b"")

        tag, problem = latest_with_retries("a/b", garbled, no_sleep)
        self.assertIsNone(tag)
        self.assertIn("IncompleteRead", problem)

    def test_an_unreadable_release_is_a_warning_not_a_failure(self):
        write(self.tmp / ".github/workflows/a.yml", "- uses: actions/checkout@v6\n")

        def failing(repo):
            raise TimeoutError("timed out")

        self.assertEqual(quiet(check_actions, self.tmp, failing, no_sleep), 0)


class NotInTheOfflineChecksTest(unittest.TestCase):
    def test_check_sh_does_not_run_the_network_check(self):
        self.assertNotIn("check_external", (REPO_ROOT / "tools/check.sh").read_text(encoding="utf-8"))

    def test_only_the_weekly_workflow_runs_it_and_never_on_push(self):
        workflows = sorted((REPO_ROOT / ".github/workflows").glob("*.yml"))
        using = [path for path in workflows if "check_external" in path.read_text(encoding="utf-8")]
        self.assertEqual([path.name for path in using], ["weekly-external-checks.yml"])
        text = using[0].read_text(encoding="utf-8")
        self.assertIn("schedule:", text)
        self.assertIn("workflow_dispatch:", text)
        for trigger in ("push:", "pull_request:", "pull_request_target:"):
            self.assertNotIn(trigger, text)
        self.assertNotIn("secrets.", text)
        self.assertNotIn(": write", text)


if __name__ == "__main__":
    unittest.main()
