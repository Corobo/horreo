#!/bin/sh
# Runs every repository check. CI runs this same script, so passing here
# means passing there (the examples build has its own workflow).
#
# Usage: tools/check.sh
# Set PYTHON to choose the interpreter (default: python3, 3.11 or newer).

set -eu
cd "$(dirname "$0")/.."

PYTHON="${PYTHON:-python3}"
if ! "$PYTHON" -c 'import sys; sys.exit(sys.version_info < (3, 11))'; then
  echo "check: $PYTHON is older than 3.11; set PYTHON to a newer interpreter" >&2
  exit 2
fi

step() {
  echo "==> $1"
}

step "tool tests"
"$PYTHON" -m unittest discover -s tools/tests -q

step "skills"
"$PYTHON" tools/validate_skills.py

step "shared files in sync"
"$PYTHON" tools/sync_shared.py --check

step "catalog"
"$PYTHON" shared/scripts/horreo_manifest.py check-catalog

step "example manifests"
for manifest in examples/*/horreo.toml; do
  [ -e "$manifest" ] || continue
  "$PYTHON" shared/scripts/horreo_manifest.py validate --manifest "$manifest"
done

step "catalog tables in docs"
"$PYTHON" tools/catalog_tables.py --check

step "markdown links"
"$PYTHON" tools/check_links.py

step "json files"
for file in .claude-plugin/marketplace.json plugins/horreo/.claude-plugin/plugin.json .claude/settings.json; do
  "$PYTHON" -m json.tool "$file" >/dev/null
  echo "$file: OK"
done

step "commit attribution"
tools/check_no_ai_attribution.sh

echo "All checks passed."
