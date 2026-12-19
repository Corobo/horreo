#!/usr/bin/env python3
"""Check what needs the network: external links and GitHub Actions versions.

Usage:
    check_external.py [--root DIR] [--only links|actions]

Not part of tools/check.sh: the result depends on other people's servers,
so it runs weekly in the `weekly-external-checks` workflow and by hand.

Links. Every http(s) URL in the tracked Markdown files, outside code
(fenced blocks and inline code hold commands and sample output, not
references). Skipped on purpose:

- template files under a skill's `assets/` and build output, like
  check_links.py;
- URLs with a placeholder (`{`, `}`, `$`, `<`, `*`, `%s`, `%d`);
- hosts that are not public: `localhost`, IP addresses, names without a
  dot (Compose services), reserved names (`example.com`, `*.test`, ...);
- hosts in SKIPPED_HOSTS, which refuse automated clients.

A link is broken when the server answers 404 or 410, or when its host
does not resolve. 401, 403, 429, 5xx, timeouts and any other failure are
warnings: they are retried, printed and do not fail the check. Fragments
(`#section`) are not verified.

Actions. Every `owner/repo@ref` after `uses:` in the tracked YAML and
Markdown files (workflows, the example's workflow and the one
`add-github-actions` writes), plus the GitHub Actions table of
`shared/references/java/versions.md`. An action is outdated when the
major version of its latest release is newer than the pinned one. A ref
that is not a version (a branch or a commit) and an action whose latest
release cannot be read are warnings.

Set GITHUB_TOKEN (or GH_TOKEN) to raise the rate limit of the releases
API; the token is sent only to api.github.com. Standard library only.

Exit status: 0 when nothing is broken or outdated, 1 otherwise.
"""

from __future__ import annotations

import argparse
import http.client
import ipaddress
import json
import os
import re
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field
from pathlib import Path
from urllib.parse import urldefrag, urlsplit

sys.path.insert(0, str(Path(__file__).resolve().parent))

from mdlinks import FENCE_RE, INLINE_CODE_RE  # noqa: E402

USER_AGENT = "external-link-check/1.0 (python-urllib)"
TIMEOUT_SECONDS = 20
ATTEMPTS = 3
WORKERS = 6

SKIPPED_DIRS = {".git", "target", "node_modules", "__pycache__", "assets"}
PLACEHOLDER_RE = re.compile(r"[{}$<*]|%[sd]")
RESERVED_HOSTS = {"example.com", "example.org", "example.net"}
RESERVED_SUFFIXES = (".example", ".test", ".invalid", ".localhost", ".local", ".internal")
# Hosts that answer automated clients with an error whatever the page.
SKIPPED_HOSTS = {
    "www.linkedin.com",  # 999 to anything that is not a browser
}

URL_RE = re.compile(r"https?://[^\s<>\"'`|\\\[\]]+")
TRAILING = ".,;:!?*_"
USES_RE = re.compile(r"^\s*(?:-\s+)?uses:\s*[\"']?([^\s\"'#]+)")
TABLE_ROW_RE = re.compile(r"^\|\s*`([\w.-]+/[\w.-]+)`\s*\|\s*`([^`]+)`\s*\|")
MAJOR_RE = re.compile(r"^v?(\d+)(?:\.\d+)*$")
VERSIONS_TABLE = "shared/references/java/versions.md"
ACTIONS_HEADING = "## GitHub Actions"

BROKEN_STATUSES = {404, 410}
DNS_FAILURE = "host does not resolve"


# --- files -----------------------------------------------------------------


def tracked_files(root: Path, suffixes: tuple[str, ...]) -> list[Path]:
    """Files with one of the suffixes: the tracked ones in a git checkout, else all."""
    try:
        listed = subprocess.run(
            ["git", "-C", str(root), "ls-files", "-z"],
            check=True,
            capture_output=True,
            text=True,
        ).stdout.split("\0")
        paths = [root / name for name in listed if name]
    except (OSError, subprocess.CalledProcessError):
        paths = [path for path in root.rglob("*") if ".git" not in path.relative_to(root).parts]
    return sorted(path for path in paths if path.suffix in suffixes and path.is_file())


def is_skipped(path: Path, root: Path) -> bool:
    return bool(SKIPPED_DIRS.intersection(path.relative_to(root).parts[:-1]))


# --- links -----------------------------------------------------------------


def clean_url(raw: str) -> str:
    """Drop the punctuation a sentence or a Markdown link leaves after a URL."""
    url = raw
    while url:
        last = url[-1]
        if last in TRAILING or (last == ")" and url.count(")") > url.count("(")):
            url = url[:-1]
        else:
            break
    return url


def iter_urls(text: str):
    """Yield (line number, URL) for every http(s) URL outside code."""
    in_fence = False
    for number, line in enumerate(text.splitlines(), start=1):
        if FENCE_RE.match(line):
            in_fence = not in_fence
            continue
        if in_fence:
            continue
        for match in URL_RE.finditer(INLINE_CODE_RE.sub("", line)):
            url = clean_url(match.group(0))
            if url:
                yield number, url


def skip_reason(url: str) -> str | None:
    """Why a URL is not fetched, or None when it must be checked."""
    if PLACEHOLDER_RE.search(url):
        return "placeholder"
    try:
        host = (urlsplit(url).hostname or "").lower()
    except ValueError:
        return "placeholder"
    if not host:
        return "placeholder"
    if host in SKIPPED_HOSTS:
        return "host refuses automated clients"
    try:
        ipaddress.ip_address(host)
        return "not a public host"
    except ValueError:
        pass
    if "." not in host or host in RESERVED_HOSTS or host.endswith(RESERVED_SUFFIXES):
        return "not a public host"
    if any(host.endswith("." + reserved) for reserved in RESERVED_HOSTS):
        return "not a public host"
    return None


@dataclass
class LinkScan:
    """URLs to fetch, each with every place that mentions it, and the skipped ones."""

    urls: dict[str, list[str]] = field(default_factory=dict)
    skipped: dict[str, str] = field(default_factory=dict)
    files: int = 0


def collect_links(root: Path) -> LinkScan:
    scan = LinkScan()
    for path in tracked_files(root, (".md",)):
        if is_skipped(path, root):
            continue
        scan.files += 1
        relative = path.relative_to(root).as_posix()
        for number, raw in iter_urls(path.read_text(encoding="utf-8")):
            url = urldefrag(raw).url
            reason = skip_reason(url)
            if reason:
                scan.skipped[url] = reason
            else:
                scan.urls.setdefault(url, []).append(f"{relative}:{number}")
    return scan


def http_status(url: str, method: str, headers: dict[str, str] | None = None) -> int:
    """Final status of a request, following redirects. Raises OSError on a network failure."""
    request = urllib.request.Request(
        url, method=method, headers={"User-Agent": USER_AGENT, "Accept": "*/*", **(headers or {})}
    )
    try:
        with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
            return response.status
    except urllib.error.HTTPError as error:
        return error.code


def is_dns_failure(error: BaseException) -> bool:
    reason = getattr(error, "reason", error)
    return isinstance(reason, socket.gaierror) and reason.errno in (
        socket.EAI_NONAME,
        getattr(socket, "EAI_NODATA", socket.EAI_NONAME),
    )


def probe(url: str, fetch) -> tuple[int | None, str]:
    """One try: HEAD, then GET when HEAD is refused or fails. Returns (status, detail)."""
    status, detail = None, ""
    for method in ("HEAD", "GET"):
        try:
            status = fetch(url, method)
        except (OSError, ValueError, http.client.HTTPException) as error:
            if is_dns_failure(error):
                return None, DNS_FAILURE
            status, detail = None, f"{type(error).__name__}: {getattr(error, 'reason', error)}"
            continue
        detail = f"HTTP {status}"
        if status < 400:
            break
    return status, detail


def check_url(url: str, fetch=http_status, sleep=time.sleep, attempts: int = ATTEMPTS) -> tuple[str, str]:
    """Return ("ok" | "broken" | "warning", detail), retrying what may be temporary."""
    detail = ""
    for attempt in range(attempts):
        status, detail = probe(url, fetch)
        if status is not None and status < 400:
            return "ok", detail
        if status in BROKEN_STATUSES:
            return "broken", detail
        if attempt + 1 < attempts:
            sleep(2 * 2**attempt)
    if detail == DNS_FAILURE:
        return "broken", detail
    return "warning", detail


def check_links(root: Path, fetch=http_status, sleep=time.sleep, workers: int = WORKERS) -> int:
    scan = collect_links(root)
    urls = sorted(scan.urls)
    with ThreadPoolExecutor(max_workers=workers) as pool:
        results = dict(zip(urls, pool.map(lambda url: check_url(url, fetch, sleep), urls)))

    broken = [url for url in urls if results[url][0] == "broken"]
    warnings = [url for url in urls if results[url][0] == "warning"]
    for label, group in (("broken", broken), ("warning", warnings)):
        for url in group:
            print(f"{label}: {url} ({results[url][1]})", file=sys.stderr)
            for where in scan.urls[url]:
                print(f"    {where}", file=sys.stderr)
    for url, reason in sorted(scan.skipped.items()):
        print(f"skipped: {url} ({reason})")
    print(
        f"external links: {len(urls)} checked in {scan.files} files, "
        f"{len(broken)} broken, {len(warnings)} warning(s), {len(scan.skipped)} skipped"
    )
    return 1 if broken else 0


# --- actions ---------------------------------------------------------------


def parse_uses(value: str) -> tuple[str, str] | None:
    """Split `owner/repo[/path]@ref` into (owner/repo, ref). None for local and Docker actions."""
    if value.startswith((".", "docker:")) or "@" not in value:
        return None
    name, ref = value.rsplit("@", 1)
    parts = name.split("/")
    if len(parts) < 2 or not all(parts[:2]) or not ref:
        return None
    return "/".join(parts[:2]), ref


def iter_uses(text: str):
    """Yield (line number, owner/repo, ref) for every `uses:` line, also inside code blocks."""
    for number, line in enumerate(text.splitlines(), start=1):
        match = USES_RE.match(line)
        parsed = parse_uses(match.group(1)) if match else None
        if parsed:
            yield number, parsed[0], parsed[1]


def iter_table(text: str):
    """Yield (line number, owner/repo, version) for the rows of the GitHub Actions table."""
    in_section = False
    for number, line in enumerate(text.splitlines(), start=1):
        if line.startswith("## "):
            in_section = line.strip() == ACTIONS_HEADING
        elif in_section:
            match = TABLE_ROW_RE.match(line)
            if match:
                yield number, match.group(1), match.group(2)


def collect_actions(root: Path) -> dict[tuple[str, str], list[str]]:
    """Map (owner/repo, ref) to every place that pins it."""
    pins: dict[tuple[str, str], list[str]] = {}
    for path in tracked_files(root, (".yml", ".yaml", ".md")):
        relative = path.relative_to(root).as_posix()
        text = path.read_text(encoding="utf-8")
        found = list(iter_uses(text))
        if relative == VERSIONS_TABLE:
            found += list(iter_table(text))
        for number, repo, ref in found:
            pins.setdefault((repo, ref), []).append(f"{relative}:{number}")
    return pins


def major(version: str) -> int | None:
    """Major number of `v7`, `v7.1.2` or `7.1`; None for a branch or a commit."""
    match = MAJOR_RE.match(version.strip())
    return int(match.group(1)) if match else None


def latest_release(repo: str) -> str:
    """Tag of the latest release of a GitHub repository. Raises OSError when it cannot be read."""
    headers = {
        "User-Agent": USER_AGENT,
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
    }
    token = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN")
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(f"https://api.github.com/repos/{repo}/releases/latest", headers=headers)
    with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
        return json.load(response)["tag_name"]


def latest_with_retries(repo: str, latest=latest_release, sleep=time.sleep, attempts: int = ATTEMPTS):
    """Return (tag, None) or (None, why it could not be read)."""
    detail = ""
    for attempt in range(attempts):
        try:
            return latest(repo), None
        except (OSError, ValueError, KeyError, http.client.HTTPException) as error:
            detail = f"{type(error).__name__}: {error}"
            if getattr(error, "code", None) == 404:
                return None, "no published release"
        if attempt + 1 < attempts:
            sleep(2 * 2**attempt)
    return None, detail


def compare_actions(pins: dict[tuple[str, str], list[str]], releases: dict[str, tuple[str | None, str | None]]):
    """Return (outdated, warnings): lists of (message, places)."""
    outdated, warnings = [], []
    for (repo, ref), places in sorted(pins.items()):
        tag, problem = releases[repo]
        pinned = major(ref)
        if pinned is None:
            warnings.append((f"{repo}@{ref}: not pinned to a version", places))
        elif tag is None:
            warnings.append((f"{repo}@{ref}: latest release unknown ({problem})", places))
        elif major(tag) is None:
            warnings.append((f"{repo}@{ref}: latest release {tag} is not a version", places))
        elif major(tag) > pinned:
            outdated.append((f"{repo}@{ref}: latest release is {tag}", places))
    return outdated, warnings


def check_actions(root: Path, latest=latest_release, sleep=time.sleep) -> int:
    pins = collect_actions(root)
    repos = sorted({repo for repo, _ in pins})
    releases = {repo: latest_with_retries(repo, latest, sleep) for repo in repos}
    outdated, warnings = compare_actions(pins, releases)
    for label, group in (("outdated", outdated), ("warning", warnings)):
        for message, places in group:
            print(f"{label}: {message}", file=sys.stderr)
            for where in places:
                print(f"    {where}", file=sys.stderr)
    for repo in repos:
        refs = ", ".join(sorted(ref for name, ref in pins if name == repo))
        print(f"action: {repo} pinned {refs}, latest {releases[repo][0] or 'unknown'}")
    print(f"actions: {len(repos)} checked, {len(outdated)} outdated, {len(warnings)} warning(s)")
    return 1 if outdated else 0


# --- command line ----------------------------------------------------------


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument("--only", choices=("links", "actions"), help="run one of the two checks")
    args = parser.parse_args(argv)
    root = args.root.resolve()

    status = 0
    if args.only != "actions":
        status |= check_links(root)
    if args.only != "links":
        status |= check_actions(root)
    return status


if __name__ == "__main__":
    sys.exit(main())
