#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/../../fixtures/example.sh" java-vertical-slice-inventory
python3 - <<'PY'
import re
from pathlib import Path
manifest = Path("horreo.toml")
text = manifest.read_text(encoding="utf-8")
cut = re.sub(r"\n\[addons\.messaging-consumer\]\n(?:[^\[\n][^\n]*\n)*", "\n", text)
assert cut != text
manifest.write_text(cut.rstrip("\n") + "\n", encoding="utf-8")
PY
