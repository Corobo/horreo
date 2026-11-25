"""Shared helpers for the tool tests."""

from __future__ import annotations

import contextlib
import io
import sys
import tempfile
import textwrap
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]

for directory in (REPO_ROOT / "tools", REPO_ROOT / "shared" / "scripts"):
    if str(directory) not in sys.path:
        sys.path.insert(0, str(directory))


def write(path: Path, content: str) -> Path:
    """Write dedented text, creating parent directories."""
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(textwrap.dedent(content).lstrip("\n"), encoding="utf-8")
    return path


class TempDirTestCase(unittest.TestCase):
    """Gives each test an empty directory in `self.tmp`."""

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.tmp = Path(directory.name).resolve()


def quiet(function, *args) -> int:
    """Call a command-line entry point with its output discarded."""
    with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
        return function(*args)
