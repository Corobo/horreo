#!/usr/bin/env bash
# Starting state of add-persistence 01: a layered project scaffolded with
# the scaffold-project templates and a plain Product class in `model`.
# Sourced by the case's scaffold script; runs in the empty workspace.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$here/../../.." && pwd)"
skill="$repo/plugins/horreo/skills/scaffold-project"
cp "$here/layered-product/horreo.toml" horreo.toml
python3 "$skill/scripts/render.py" "$skill/assets/java/base" . --manifest horreo.toml >/dev/null
python3 "$skill/scripts/render.py" "$skill/assets/java/layered" . --manifest horreo.toml >/dev/null
cp "$here/layered-product/Product.java" src/main/java/com/acme/catalog/model/Product.java
