#!/usr/bin/env bash
# A hexagonal project scaffolded with no add-ons, rendered from the
# scaffold-project templates. Sourced by a case's scaffold script; runs in
# the empty workspace.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$here/../../.." && pwd)"
skill="$repo/plugins/horreo/skills/scaffold-project"
cp "$here/hexagonal-empty/horreo.toml" horreo.toml
python3 "$skill/scripts/render.py" "$skill/assets/java/base" . --manifest horreo.toml >/dev/null
python3 "$skill/scripts/render.py" "$skill/assets/java/hexagonal" . --manifest horreo.toml \
  --vars-file "$skill/assets/java/hexagonal-namings.toml:ports-and-adapters" >/dev/null
