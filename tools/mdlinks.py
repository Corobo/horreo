"""Find broken relative links in Markdown files. Standard library only."""

from __future__ import annotations

import re
from pathlib import Path

LINK_RE = re.compile(r"!?\[[^\]]*\]\(\s*<?([^)\s>]+)>?(?:\s+\"[^\"]*\")?\s*\)")
FENCE_RE = re.compile(r"^\s*(```|~~~)")
INLINE_CODE_RE = re.compile(r"`[^`\n]*`")
EXTERNAL_RE = re.compile(r"^[a-zA-Z][a-zA-Z0-9+.-]*:")


def iter_links(text: str):
    """Yield (line number, target) for every link outside code."""
    in_fence = False
    for number, line in enumerate(text.splitlines(), start=1):
        if FENCE_RE.match(line):
            in_fence = not in_fence
            continue
        if in_fence:
            continue
        for match in LINK_RE.finditer(INLINE_CODE_RE.sub("", line)):
            yield number, match.group(1)


def broken_links(markdown_file: Path, boundary: Path | None = None) -> list[str]:
    """Return a message per relative link that does not resolve.

    External links (with a scheme) and pure anchors are ignored. When
    `boundary` is given, links that resolve outside that directory are
    reported too, even if the target exists.
    """
    problems: list[str] = []
    text = markdown_file.read_text(encoding="utf-8")
    for number, target in iter_links(text):
        if EXTERNAL_RE.match(target) or target.startswith("#"):
            continue
        path_part = target.split("#", 1)[0].split("?", 1)[0]
        if not path_part:
            continue
        resolved = (markdown_file.parent / path_part).resolve()
        where = f"{markdown_file}:{number}"
        if boundary is not None and not resolved.is_relative_to(boundary.resolve()):
            problems.append(f"{where}: link '{target}' leaves {boundary}")
        elif not resolved.exists():
            problems.append(f"{where}: link '{target}' does not resolve")
    return problems
